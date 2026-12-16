package com.shengyitong.erp.finance.service;

import com.shengyitong.erp.common.api.BizException;
import com.shengyitong.erp.common.api.ErrorCode;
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
 * 采购闭环的应付立账、退货冲减、付款核销与预付冲应付。资金流水只在真实付款时写出。
 */
@Service
public class FinanceTradeService {

    public record Alloc(Long billId, BigDecimal amount) {}

    private final FinArApBillMapper billMapper;
    private final FinPartnerBalanceMapper partnerBalanceMapper;
    private final FinAccountBalanceMapper accountBalanceMapper;
    private final FinCashLedgerMapper cashLedgerMapper;

    public FinanceTradeService(FinArApBillMapper billMapper,
                               FinPartnerBalanceMapper partnerBalanceMapper,
                               FinAccountBalanceMapper accountBalanceMapper,
                               FinCashLedgerMapper cashLedgerMapper) {
        this.billMapper = billMapper;
        this.partnerBalanceMapper = partnerBalanceMapper;
        this.accountBalanceMapper = accountBalanceMapper;
        this.cashLedgerMapper = cashLedgerMapper;
    }

    public FinArApBill openAp(Long partnerId, String sourceDocType, Long sourceDocId, String sourceDocNo,
                              LocalDate bizDate, BigDecimal amount) {
        TenantContext ctx = TenantContextHolder.require();
        BigDecimal amt = money(amount);
        if (amt.compareTo(BigDecimal.ZERO) < 0) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "应付金额不能为负");
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        FinPartnerBalance partner = lockOrCreatePartner(ctx.tenantId(), ctx.bookId(), partnerId, now);
        partner.setApBalance(money(partner.getApBalance()).add(amt));
        partner.setUpdatedAt(now);
        partnerBalanceMapper.updateById(partner);

        FinArApBill bill = new FinArApBill();
        bill.setTenantId(ctx.tenantId());
        bill.setBookId(ctx.bookId());
        bill.setBillNo(sourceDocNo);
        bill.setBillType("AP");
        bill.setPartnerId(partnerId);
        bill.setSourceDocType(sourceDocType);
        bill.setSourceDocId(sourceDocId);
        bill.setSourceDocNo(sourceDocNo);
        bill.setBizDate(bizDate);
        bill.setOriginalAmount(amt);
        bill.setReturnAdjAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        bill.setNetAmount(amt);
        bill.setWrittenOffAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        bill.setUnsettledAmount(amt);
        bill.setStatus(amt.compareTo(BigDecimal.ZERO) == 0 ? "SETTLED" : "OPEN");
        bill.setVersion(0);
        bill.setCreatedAt(now);
        bill.setUpdatedAt(now);
        billMapper.insert(bill);
        return bill;
    }

    public void reverseOpenAp(Long billId) {
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        FinArApBill peeked = billMapper.selectById(billId);
        if (peeked == null || !ctx.bookId().equals(peeked.getBookId())) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "应付单不存在");
        }
        FinPartnerBalance partner = lockOrCreatePartner(ctx.tenantId(), ctx.bookId(), peeked.getPartnerId(), now);
        FinArApBill bill = requireBill(ctx.bookId(), billId);
        if (money(bill.getWrittenOffAmount()).compareTo(BigDecimal.ZERO) > 0
                || money(bill.getReturnAdjAmount()).compareTo(BigDecimal.ZERO) > 0) {
            throw new BizException(ErrorCode.ERR_DOC_HAS_WRITEOFF);
        }
        if ("CANCELLED".equals(bill.getStatus())) {
            return;
        }
        BigDecimal hit = money(bill.getUnsettledAmount());
        BigDecimal ap = money(partner.getApBalance()).subtract(hit);
        if (ap.compareTo(BigDecimal.ZERO) < 0) {
            throw new BizException(ErrorCode.ERR_DOC_HAS_DOWNSTREAM, "应付余额已被后续业务占用，不能反审核");
        }
        partner.setApBalance(ap);
        partner.setUpdatedAt(now);
        partnerBalanceMapper.updateById(partner);
        bill.setStatus("CANCELLED");
        bill.setUnsettledAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        bill.setUpdatedAt(now);
        billMapper.updateById(bill);
    }

    public ApReturnMath.Result applyPurchaseReturn(Long billId, BigDecimal returnAmount) {
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        FinArApBill peeked = billMapper.selectById(billId);
        if (peeked == null || !ctx.bookId().equals(peeked.getBookId())) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "应付单不存在");
        }
        FinPartnerBalance partner = lockOrCreatePartner(ctx.tenantId(), ctx.bookId(), peeked.getPartnerId(), now);
        FinArApBill bill = requireBill(ctx.bookId(), billId);
        if ("CANCELLED".equals(bill.getStatus())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "应付单已作废");
        }
        BigDecimal ret = money(returnAmount);
        BigDecimal room = money(bill.getOriginalAmount()).subtract(money(bill.getReturnAdjAmount()));
        if (ret.compareTo(room) > 0) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "退货金额超过应付净额");
        }
        ApReturnMath.Result result = ApReturnMath.apply(
                bill.getOriginalAmount(), bill.getReturnAdjAmount(), bill.getWrittenOffAmount(), ret);
        BigDecimal ap = money(partner.getApBalance()).subtract(result.apReduced());
        if (ap.compareTo(BigDecimal.ZERO) < 0) {
            throw new BizException(ErrorCode.ERR_DOC_HAS_DOWNSTREAM, "应付余额不足，不能冲减");
        }
        partner.setApBalance(ap);
        partner.setPreApBalance(money(partner.getPreApBalance()).add(result.prepayAdded()));
        partner.setUpdatedAt(now);
        partnerBalanceMapper.updateById(partner);
        applyBill(bill, result.returnAdj(), result.net(), result.writtenOff(), result.unsettled(), now);
        return result;
    }

    public void reversePurchaseReturn(Long billId, BigDecimal returnAmount, BigDecimal apReduced,
                                      BigDecimal prepayAdded, BigDecimal writtenOffBefore) {
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        FinArApBill peeked = billMapper.selectById(billId);
        if (peeked == null || !ctx.bookId().equals(peeked.getBookId())) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "应付单不存在");
        }
        FinPartnerBalance partner = lockOrCreatePartner(ctx.tenantId(), ctx.bookId(), peeked.getPartnerId(), now);
        FinArApBill bill = requireBill(ctx.bookId(), billId);
        BigDecimal ret = money(returnAmount);
        BigDecimal adj = money(bill.getReturnAdjAmount()).subtract(ret);
        if (adj.compareTo(BigDecimal.ZERO) < 0) {
            throw new BizException(ErrorCode.ERR_DOC_HAS_DOWNSTREAM, "应付冲减已被后续退货占用");
        }
        BigDecimal net = money(bill.getOriginalAmount()).subtract(adj);
        BigDecimal written = money(writtenOffBefore);
        if (written.compareTo(net) > 0) {
            throw new BizException(ErrorCode.ERR_DOC_HAS_WRITEOFF);
        }
        BigDecimal pre = money(partner.getPreApBalance()).subtract(money(prepayAdded));
        if (pre.compareTo(BigDecimal.ZERO) < 0) {
            throw new BizException(ErrorCode.ERR_DOC_HAS_DOWNSTREAM, "退货转出的预付已被后续使用，不能反审核");
        }
        partner.setPreApBalance(pre);
        partner.setApBalance(money(partner.getApBalance()).add(money(apReduced)));
        partner.setUpdatedAt(now);
        partnerBalanceMapper.updateById(partner);
        applyBill(bill, adj, net, written, net.subtract(written), now);
    }

    public void applyCashPayment(Long partnerId, Long accountId, BigDecimal payAmount, List<Alloc> allocs,
                                 String docType, Long docId, String docNo, LocalDate bizDate) {
        TenantContext ctx = TenantContextHolder.require();
        BigDecimal pay = money(payAmount);
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        FinPartnerBalance partner = lockOrCreatePartner(ctx.tenantId(), ctx.bookId(), partnerId, now);
        BigDecimal allocated = applyAllocations(ctx, partnerId, allocs, pay);
        BigDecimal prepay = pay.subtract(allocated);
        BigDecimal ap = money(partner.getApBalance()).subtract(allocated);
        if (ap.compareTo(BigDecimal.ZERO) < 0) {
            throw new BizException(ErrorCode.ERR_OVER_WRITEOFF, "应付余额小于本次核销金额");
        }
        partner.setApBalance(ap);
        partner.setPreApBalance(money(partner.getPreApBalance()).add(prepay));
        partner.setUpdatedAt(now);
        partnerBalanceMapper.updateById(partner);

        FinAccountBalance account = lockOrCreateAccount(ctx.tenantId(), ctx.bookId(), accountId, now);
        BigDecimal after = money(account.getBalance()).subtract(pay);
        account.setBalance(after);
        account.setUpdatedAt(now);
        accountBalanceMapper.updateById(account);

        FinCashLedger ledger = new FinCashLedger();
        ledger.setTenantId(ctx.tenantId());
        ledger.setBookId(ctx.bookId());
        ledger.setBizDate(bizDate);
        ledger.setAccountId(accountId);
        ledger.setPartnerId(partnerId);
        ledger.setDocType(docType);
        ledger.setDocId(docId);
        ledger.setDocNo(docNo);
        ledger.setDirection("OUT");
        ledger.setAmountDelta(pay.negate());
        ledger.setAfterBalance(after);
        ledger.setRemark("付款");
        ledger.setCreatedBy(ctx.memberId());
        ledger.setCreatedAt(now);
        cashLedgerMapper.insert(ledger);
    }

    public void reverseCashPayment(Long partnerId, Long accountId, BigDecimal payAmount, List<Alloc> allocs,
                                   String docType, Long docId, String docNo, LocalDate bizDate) {
        TenantContext ctx = TenantContextHolder.require();
        BigDecimal pay = money(payAmount);
        BigDecimal allocated = sumAlloc(allocs);
        BigDecimal prepay = pay.subtract(allocated);
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        FinPartnerBalance partner = lockOrCreatePartner(ctx.tenantId(), ctx.bookId(), partnerId, now);
        BigDecimal pre = money(partner.getPreApBalance()).subtract(prepay);
        if (pre.compareTo(BigDecimal.ZERO) < 0) {
            throw new BizException(ErrorCode.ERR_DOC_HAS_DOWNSTREAM, "本次付款形成的预付已被使用，不能反审核");
        }
        partner.setPreApBalance(pre);
        partner.setApBalance(money(partner.getApBalance()).add(allocated));
        partner.setUpdatedAt(now);
        partnerBalanceMapper.updateById(partner);
        reverseAllocations(ctx, partnerId, allocs);

        FinAccountBalance account = lockOrCreateAccount(ctx.tenantId(), ctx.bookId(), accountId, now);
        BigDecimal after = money(account.getBalance()).add(pay);
        account.setBalance(after);
        account.setUpdatedAt(now);
        accountBalanceMapper.updateById(account);

        FinCashLedger ledger = new FinCashLedger();
        ledger.setTenantId(ctx.tenantId());
        ledger.setBookId(ctx.bookId());
        ledger.setBizDate(bizDate);
        ledger.setAccountId(accountId);
        ledger.setPartnerId(partnerId);
        ledger.setDocType(docType);
        ledger.setDocId(docId);
        ledger.setDocNo(docNo);
        ledger.setDirection("IN");
        ledger.setAmountDelta(pay);
        ledger.setAfterBalance(after);
        ledger.setRemark("付款反审核");
        ledger.setCreatedBy(ctx.memberId());
        ledger.setCreatedAt(now);
        cashLedgerMapper.insert(ledger);
    }

    public void addPrepay(Long partnerId, BigDecimal amount) {
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        FinPartnerBalance partner = lockOrCreatePartner(ctx.tenantId(), ctx.bookId(), partnerId, now);
        partner.setPreApBalance(money(partner.getPreApBalance()).add(money(amount)));
        partner.setUpdatedAt(now);
        partnerBalanceMapper.updateById(partner);
    }

    public void consumePrepay(Long partnerId, BigDecimal amount) {
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        FinPartnerBalance partner = lockOrCreatePartner(ctx.tenantId(), ctx.bookId(), partnerId, now);
        BigDecimal pre = money(partner.getPreApBalance()).subtract(money(amount));
        if (pre.compareTo(BigDecimal.ZERO) < 0) {
            throw new BizException(ErrorCode.ERR_DOC_HAS_DOWNSTREAM, "预付已被后续使用，不能反审核");
        }
        partner.setPreApBalance(pre);
        partner.setUpdatedAt(now);
        partnerBalanceMapper.updateById(partner);
    }

    public void applyPrepayOffset(Long partnerId, BigDecimal amount, List<Alloc> allocs) {
        TenantContext ctx = TenantContextHolder.require();
        BigDecimal pay = money(amount);
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        FinPartnerBalance partner = lockOrCreatePartner(ctx.tenantId(), ctx.bookId(), partnerId, now);
        BigDecimal allocated = applyAllocations(ctx, partnerId, allocs, pay);
        if (allocated.compareTo(pay) != 0) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "预付冲应付必须全额核销到应付单");
        }
        BigDecimal pre = money(partner.getPreApBalance()).subtract(pay);
        if (pre.compareTo(BigDecimal.ZERO) < 0) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "预付余额不足");
        }
        BigDecimal ap = money(partner.getApBalance()).subtract(pay);
        if (ap.compareTo(BigDecimal.ZERO) < 0) {
            throw new BizException(ErrorCode.ERR_OVER_WRITEOFF, "应付余额小于本次冲销金额");
        }
        partner.setPreApBalance(pre);
        partner.setApBalance(ap);
        partner.setUpdatedAt(now);
        partnerBalanceMapper.updateById(partner);
    }

    public void reversePrepayOffset(Long partnerId, BigDecimal amount, List<Alloc> allocs) {
        TenantContext ctx = TenantContextHolder.require();
        BigDecimal pay = money(amount);
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        FinPartnerBalance partner = lockOrCreatePartner(ctx.tenantId(), ctx.bookId(), partnerId, now);
        partner.setPreApBalance(money(partner.getPreApBalance()).add(pay));
        BigDecimal ap = money(partner.getApBalance()).add(pay);
        partner.setApBalance(ap);
        partner.setUpdatedAt(now);
        partnerBalanceMapper.updateById(partner);
        reverseAllocations(ctx, partnerId, allocs);
    }

    private BigDecimal applyAllocations(TenantContext ctx, Long partnerId, List<Alloc> allocs, BigDecimal pay) {
        List<Alloc> ordered = allocs == null ? List.of() : allocs.stream()
                .sorted(Comparator.comparing(Alloc::billId))
                .toList();
        BigDecimal allocated = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        for (Alloc alloc : ordered) {
            BigDecimal amt = money(alloc.amount());
            if (amt.compareTo(BigDecimal.ZERO) <= 0) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, "核销金额必须大于 0");
            }
            FinArApBill bill = requireBill(ctx.bookId(), alloc.billId());
            if (!partnerId.equals(bill.getPartnerId()) || !"AP".equals(bill.getBillType()) || "CANCELLED".equals(bill.getStatus())) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, "核销目标不是该供应商的未结应付");
            }
            if (amt.compareTo(money(bill.getUnsettledAmount())) > 0) {
                throw new BizException(ErrorCode.ERR_OVER_WRITEOFF);
            }
            BigDecimal written = money(bill.getWrittenOffAmount()).add(amt);
            BigDecimal unsettled = money(bill.getUnsettledAmount()).subtract(amt);
            applyBill(bill, bill.getReturnAdjAmount(), bill.getNetAmount(), written, unsettled, now);
            allocated = allocated.add(amt);
        }
        if (allocated.compareTo(pay) > 0) {
            throw new BizException(ErrorCode.ERR_OVER_WRITEOFF, "核销合计不能超过付款金额");
        }
        return allocated;
    }

    private void reverseAllocations(TenantContext ctx, Long partnerId, List<Alloc> allocs) {
        List<Alloc> ordered = allocs == null ? List.of() : allocs.stream()
                .sorted(Comparator.comparing(Alloc::billId))
                .toList();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        for (Alloc alloc : ordered) {
            FinArApBill bill = requireBill(ctx.bookId(), alloc.billId());
            if (!partnerId.equals(bill.getPartnerId())) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, "核销明细与供应商不一致");
            }
            BigDecimal amt = money(alloc.amount());
            if (money(bill.getWrittenOffAmount()).compareTo(amt) < 0) {
                throw new BizException(ErrorCode.ERR_DOC_HAS_DOWNSTREAM, "应付核销已被后续退货或冲销占用");
            }
            BigDecimal written = money(bill.getWrittenOffAmount()).subtract(amt);
            BigDecimal unsettled = money(bill.getNetAmount()).subtract(written);
            applyBill(bill, bill.getReturnAdjAmount(), bill.getNetAmount(), written, unsettled, now);
        }
    }

    private void applyBill(FinArApBill bill, BigDecimal returnAdj, BigDecimal net, BigDecimal writtenOff,
                           BigDecimal unsettled, LocalDateTime now) {
        bill.setReturnAdjAmount(money(returnAdj));
        bill.setNetAmount(money(net));
        bill.setWrittenOffAmount(money(writtenOff));
        bill.setUnsettledAmount(money(unsettled));
        if ("CANCELLED".equals(bill.getStatus())) {
            bill.setStatus("CANCELLED");
        } else if (money(unsettled).compareTo(BigDecimal.ZERO) == 0) {
            bill.setStatus("SETTLED");
        } else if (money(writtenOff).compareTo(BigDecimal.ZERO) > 0 || money(returnAdj).compareTo(BigDecimal.ZERO) > 0) {
            bill.setStatus("PARTIAL");
        } else {
            bill.setStatus("OPEN");
        }
        bill.setUpdatedAt(now);
        billMapper.updateById(bill);
    }

    private FinArApBill requireBill(Long bookId, Long billId) {
        FinArApBill bill = billMapper.selectForUpdate(billId, bookId);
        if (bill == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "应付单不存在");
        }
        return bill;
    }

    private BigDecimal sumAlloc(List<Alloc> allocs) {
        BigDecimal sum = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        if (allocs == null) {
            return sum;
        }
        for (Alloc alloc : allocs) {
            sum = sum.add(money(alloc.amount()));
        }
        return sum;
    }

    private FinPartnerBalance lockOrCreatePartner(Long tenantId, Long bookId, Long partnerId, LocalDateTime now) {
        FinPartnerBalance bal = partnerBalanceMapper.selectForUpdate(tenantId, bookId, partnerId);
        if (bal != null) {
            return bal;
        }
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
            // 并发插入后重新加锁
        }
        return partnerBalanceMapper.selectForUpdate(tenantId, bookId, partnerId);
    }

    private FinAccountBalance lockOrCreateAccount(Long tenantId, Long bookId, Long accountId, LocalDateTime now) {
        FinAccountBalance bal = accountBalanceMapper.selectForUpdate(tenantId, bookId, accountId);
        if (bal != null) {
            return bal;
        }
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
            // 并发插入后重新加锁
        }
        return accountBalanceMapper.selectForUpdate(tenantId, bookId, accountId);
    }

    private static BigDecimal money(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }
}
