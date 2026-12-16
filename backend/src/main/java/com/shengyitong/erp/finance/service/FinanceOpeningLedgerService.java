package com.shengyitong.erp.finance.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.shengyitong.erp.common.context.TenantContext;
import com.shengyitong.erp.common.context.TenantContextHolder;
import com.shengyitong.erp.finance.entity.FinAccountBalance;
import com.shengyitong.erp.finance.entity.FinArApBill;
import com.shengyitong.erp.finance.entity.FinCashLedger;
import com.shengyitong.erp.finance.entity.FinPartnerBalance;
import com.shengyitong.erp.finance.mapper.FinAccountBalanceMapper;
import com.shengyitong.erp.finance.mapper.FinArApBillMapper;
import com.shengyitong.erp.finance.mapper.FinCashLedgerMapper;
import com.shengyitong.erp.finance.mapper.FinPartnerBalanceMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;

/**
 * 往来与资金期初落账领域服务：
 * - 按 partnerId ASC 顺序行锁 fin_partner_balance，同时为 AR/AP 生成 fin_ar_ap_bill 立账单；
 * - 按 accountId ASC 顺序行锁 fin_account_balance，同时写入 fin_cash_ledger 不可变 INIT 流水。
 */
@Service
public class FinanceOpeningLedgerService {

    public record OpeningPartnerItem(Long sourceRowId, Long partnerId, String direction, BigDecimal amount, String remark) {}
    public record OpeningCashItem(Long sourceRowId, Long accountId, BigDecimal balance, String remark) {}

    private final FinPartnerBalanceMapper partnerBalanceMapper;
    private final FinArApBillMapper arApBillMapper;
    private final FinAccountBalanceMapper accountBalanceMapper;
    private final FinCashLedgerMapper cashLedgerMapper;

    public FinanceOpeningLedgerService(FinPartnerBalanceMapper partnerBalanceMapper,
                                       FinArApBillMapper arApBillMapper,
                                       FinAccountBalanceMapper accountBalanceMapper,
                                       FinCashLedgerMapper cashLedgerMapper) {
        this.partnerBalanceMapper = partnerBalanceMapper;
        this.arApBillMapper = arApBillMapper;
        this.accountBalanceMapper = accountBalanceMapper;
        this.cashLedgerMapper = cashLedgerMapper;
    }

    public void applyOpeningPartners(LocalDate cutoffDate, List<OpeningPartnerItem> items) {
        if (items == null || items.isEmpty()) return;
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        List<OpeningPartnerItem> ordered = items.stream()
                .sorted(Comparator.comparing(OpeningPartnerItem::partnerId).thenComparing(OpeningPartnerItem::direction))
                .toList();

        for (OpeningPartnerItem item : ordered) {
            BigDecimal amt = item.amount().setScale(2, RoundingMode.HALF_UP);
            if (amt.compareTo(BigDecimal.ZERO) <= 0) continue;

            FinPartnerBalance bal = lockOrCreatePartnerBalance(ctx.tenantId(), ctx.bookId(), item.partnerId(), now);
            switch (item.direction()) {
                case "AR" -> bal.setArBalance(bal.getArBalance().add(amt).setScale(2, RoundingMode.HALF_UP));
                case "PRE_AR" -> bal.setPreArBalance(bal.getPreArBalance().add(amt).setScale(2, RoundingMode.HALF_UP));
                case "AP" -> bal.setApBalance(bal.getApBalance().add(amt).setScale(2, RoundingMode.HALF_UP));
                case "PRE_AP" -> bal.setPreApBalance(bal.getPreApBalance().add(amt).setScale(2, RoundingMode.HALF_UP));
                default -> throw new IllegalArgumentException("不支持的往来期初方向: " + item.direction());
            }
            bal.setUpdatedAt(now);
            partnerBalanceMapper.updateById(bal);

            // AR / AP 同步生成期初立账单，供 S2/S3 核销
            if ("AR".equals(item.direction()) || "AP".equals(item.direction())) {
                FinArApBill bill = new FinArApBill();
                bill.setTenantId(ctx.tenantId());
                bill.setBookId(ctx.bookId());
                bill.setBillNo("INIT-" + item.direction() + "-" + item.sourceRowId());
                bill.setBillType(item.direction());
                bill.setPartnerId(item.partnerId());
                bill.setSourceDocType("INIT");
                bill.setSourceDocId(item.sourceRowId());
                bill.setSourceDocNo("INIT-PARTNER-" + cutoffDate);
                bill.setBizDate(cutoffDate);
                bill.setOriginalAmount(amt);
                bill.setReturnAdjAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
                bill.setNetAmount(amt);
                bill.setWrittenOffAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
                bill.setUnsettledAmount(amt);
                bill.setStatus("OPEN");
                bill.setVersion(0);
                bill.setCreatedAt(now);
                bill.setUpdatedAt(now);
                arApBillMapper.insert(bill);
            }
        }
    }

    public void applyOpeningCash(LocalDate cutoffDate, List<OpeningCashItem> items) {
        if (items == null || items.isEmpty()) return;
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        List<OpeningCashItem> ordered = items.stream()
                .sorted(Comparator.comparing(OpeningCashItem::accountId))
                .toList();

        for (OpeningCashItem item : ordered) {
            BigDecimal amt = item.balance().setScale(2, RoundingMode.HALF_UP);
            FinAccountBalance bal = lockOrCreateAccountBalance(ctx.tenantId(), ctx.bookId(), item.accountId(), now);
            BigDecimal newBal = bal.getBalance().add(amt).setScale(2, RoundingMode.HALF_UP);
            bal.setBalance(newBal);
            bal.setUpdatedAt(now);
            accountBalanceMapper.updateById(bal);

            if (amt.compareTo(BigDecimal.ZERO) > 0) {
                FinCashLedger ledger = new FinCashLedger();
                ledger.setTenantId(ctx.tenantId());
                ledger.setBookId(ctx.bookId());
                ledger.setBizDate(cutoffDate);
                ledger.setAccountId(item.accountId());
                ledger.setDocType("INIT");
                ledger.setDocId(item.sourceRowId());
                ledger.setDocNo("INIT-CASH-" + cutoffDate);
                ledger.setDirection("IN");
                ledger.setAmountDelta(amt);
                ledger.setAfterBalance(newBal);
                ledger.setRemark(item.remark() == null ? "现金银行期初启用" : item.remark());
                ledger.setCreatedBy(ctx.memberId());
                ledger.setCreatedAt(now);
                cashLedgerMapper.insert(ledger);
            }
        }
    }

    public List<FinPartnerBalance> listPartnerBalances() {
        TenantContext ctx = TenantContextHolder.require();
        return partnerBalanceMapper.selectList(new LambdaQueryWrapper<FinPartnerBalance>()
                .eq(FinPartnerBalance::getBookId, ctx.bookId())
                .orderByAsc(FinPartnerBalance::getPartnerId));
    }

    public List<FinAccountBalance> listAccountBalances() {
        TenantContext ctx = TenantContextHolder.require();
        return accountBalanceMapper.selectList(new LambdaQueryWrapper<FinAccountBalance>()
                .eq(FinAccountBalance::getBookId, ctx.bookId())
                .orderByAsc(FinAccountBalance::getAccountId));
    }

    public List<FinArApBill> listArApBills() {
        TenantContext ctx = TenantContextHolder.require();
        return arApBillMapper.selectList(new LambdaQueryWrapper<FinArApBill>()
                .eq(FinArApBill::getBookId, ctx.bookId())
                .orderByAsc(FinArApBill::getId));
    }

    private FinPartnerBalance lockOrCreatePartnerBalance(Long tenantId, Long bookId, Long partnerId, LocalDateTime now) {
        FinPartnerBalance bal = partnerBalanceMapper.selectForUpdate(tenantId, bookId, partnerId);
        if (bal != null) return bal;
        FinPartnerBalance init = new FinPartnerBalance();
        init.setTenantId(tenantId);
        init.setBookId(bookId);
        init.setPartnerId(partnerId);
        init.setArBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        init.setPreArBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        init.setApBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        init.setPreApBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        init.setVersion(0);
        init.setUpdatedAt(now);
        try {
            partnerBalanceMapper.insert(init);
        } catch (DuplicateKeyException ignored) {
        }
        return partnerBalanceMapper.selectForUpdate(tenantId, bookId, partnerId);
    }

    private FinAccountBalance lockOrCreateAccountBalance(Long tenantId, Long bookId, Long accountId, LocalDateTime now) {
        FinAccountBalance bal = accountBalanceMapper.selectForUpdate(tenantId, bookId, accountId);
        if (bal != null) return bal;
        FinAccountBalance init = new FinAccountBalance();
        init.setTenantId(tenantId);
        init.setBookId(bookId);
        init.setAccountId(accountId);
        init.setBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        init.setVersion(0);
        init.setUpdatedAt(now);
        try {
            accountBalanceMapper.insert(init);
        } catch (DuplicateKeyException ignored) {
        }
        return accountBalanceMapper.selectForUpdate(tenantId, bookId, accountId);
    }
}
