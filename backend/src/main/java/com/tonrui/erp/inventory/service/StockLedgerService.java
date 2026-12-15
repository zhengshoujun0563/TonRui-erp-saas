package com.tonrui.erp.inventory.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tonrui.erp.common.api.BizException;
import com.tonrui.erp.common.api.ErrorCode;
import com.tonrui.erp.common.context.TenantContext;
import com.tonrui.erp.common.context.TenantContextHolder;
import com.tonrui.erp.inventory.entity.InvStockBalance;
import com.tonrui.erp.inventory.entity.InvStockLedger;
import com.tonrui.erp.inventory.mapper.InvStockBalanceMapper;
import com.tonrui.erp.inventory.mapper.InvStockLedgerMapper;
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
 * 库存结存与移动加权平均成本核心领域服务（ADR-003 + ADR-004）。
 * 加锁顺序严格按 (warehouseId ASC, skuId ASC) 执行，彻底杜绝并发死锁。
 */
@Service
public class StockLedgerService {

    public record InboundMutation(Long lineId, Long warehouseId, Long skuId, BigDecimal qty, BigDecimal unitCost, BigDecimal amount) {}

    private final InvStockBalanceMapper balanceMapper;
    private final InvStockLedgerMapper ledgerMapper;

    public StockLedgerService(InvStockBalanceMapper balanceMapper, InvStockLedgerMapper ledgerMapper) {
        this.balanceMapper = balanceMapper;
        this.ledgerMapper = ledgerMapper;
    }

    public void postInboundBatch(LocalDate bizDate, String docType, Long docId, String docNo, List<InboundMutation> lines) {
        TenantContext ctx = TenantContextHolder.require();
        List<InboundMutation> ordered = lines.stream()
                .sorted(Comparator.comparing(InboundMutation::warehouseId).thenComparing(InboundMutation::skuId))
                .toList();

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        for (InboundMutation m : ordered) {
            InvStockBalance bal = lockOrCreateBalance(ctx.tenantId(), ctx.bookId(), m.warehouseId(), m.skuId(), now);

            BigDecimal newQty = bal.getOnHandQty().add(m.qty()).setScale(4, RoundingMode.HALF_UP);
            BigDecimal newTotalCost = bal.getTotalCost().add(m.amount()).setScale(2, RoundingMode.HALF_UP);
            BigDecimal newAvg = newQty.compareTo(BigDecimal.ZERO) > 0
                    ? newTotalCost.divide(newQty, 6, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP);

            bal.setOnHandQty(newQty);
            bal.setTotalCost(newTotalCost);
            bal.setAvgUnitCost(newAvg);
            bal.setLastInUnitCost(m.unitCost().setScale(6, RoundingMode.HALF_UP));
            bal.setCostAbnormalFlag(isCostAbnormal(newQty, newTotalCost));
            bal.setUpdatedAt(now);
            balanceMapper.updateById(bal);

            InvStockLedger ledger = new InvStockLedger();
            ledger.setTenantId(ctx.tenantId());
            ledger.setBookId(ctx.bookId());
            ledger.setBizDate(bizDate);
            ledger.setDocType(docType);
            ledger.setDocId(docId);
            ledger.setDocNo(docNo);
            ledger.setDocLineId(m.lineId());
            ledger.setWarehouseId(m.warehouseId());
            ledger.setSkuId(m.skuId());
            ledger.setDirection("IN");
            ledger.setQtyDelta(m.qty().setScale(4, RoundingMode.HALF_UP));
            ledger.setUnitCost(m.unitCost().setScale(6, RoundingMode.HALF_UP));
            ledger.setCostDelta(m.amount().setScale(2, RoundingMode.HALF_UP));
            ledger.setAfterQty(newQty);
            ledger.setAfterTotalCost(newTotalCost);
            ledger.setAfterAvgCost(newAvg);
            ledger.setCreatedBy(ctx.memberId());
            ledger.setCreatedAt(now);
            ledgerMapper.insert(ledger);
        }
    }

    public void reverseInboundBatch(LocalDate bizDate, String docType, Long docId, String docNo,
                                    LocalDateTime originalPostedAt, List<InboundMutation> lines) {
        TenantContext ctx = TenantContextHolder.require();
        List<InboundMutation> ordered = lines.stream()
                .sorted(Comparator.comparing(InboundMutation::warehouseId).thenComparing(InboundMutation::skuId))
                .toList();

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        for (InboundMutation m : ordered) {
            // 规则：入库后如该仓该商品已发生后续出库（移动加权均价已传导），禁止直接反审核
            Long subsequentOut = ledgerMapper.selectCount(new LambdaQueryWrapper<InvStockLedger>()
                    .eq(InvStockLedger::getBookId, ctx.bookId())
                    .eq(InvStockLedger::getWarehouseId, m.warehouseId())
                    .eq(InvStockLedger::getSkuId, m.skuId())
                    .eq(InvStockLedger::getDirection, "OUT")
                    .gt(InvStockLedger::getCreatedAt, originalPostedAt));
            if (subsequentOut != null && subsequentOut > 0) {
                throw new BizException(ErrorCode.ERR_UNPOST_SUBSEQUENT_OUTBOUND);
            }

            InvStockBalance bal = lockOrCreateBalance(ctx.tenantId(), ctx.bookId(), m.warehouseId(), m.skuId(), now);
            BigDecimal newQty = bal.getOnHandQty().subtract(m.qty()).setScale(4, RoundingMode.HALF_UP);
            if (newQty.compareTo(BigDecimal.ZERO) < 0) {
                throw new BizException(ErrorCode.ERR_UNPOST_CAUSES_NEGATIVE_STOCK);
            }
            BigDecimal newTotalCost = newQty.compareTo(BigDecimal.ZERO) == 0
                    ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                    : bal.getTotalCost().subtract(m.amount()).setScale(2, RoundingMode.HALF_UP);
            BigDecimal newAvg = newQty.compareTo(BigDecimal.ZERO) > 0
                    ? newTotalCost.divide(newQty, 6, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP);

            bal.setOnHandQty(newQty);
            bal.setTotalCost(newTotalCost);
            bal.setAvgUnitCost(newAvg);
            bal.setCostAbnormalFlag(isCostAbnormal(newQty, newTotalCost));
            bal.setUpdatedAt(now);
            balanceMapper.updateById(bal);

            InvStockLedger rev = new InvStockLedger();
            rev.setTenantId(ctx.tenantId());
            rev.setBookId(ctx.bookId());
            rev.setBizDate(bizDate);
            rev.setDocType(docType + "_UNPOST");
            rev.setDocId(docId);
            rev.setDocNo(docNo);
            rev.setDocLineId(m.lineId());
            rev.setWarehouseId(m.warehouseId());
            rev.setSkuId(m.skuId());
            rev.setDirection("OUT");
            rev.setQtyDelta(m.qty().negate().setScale(4, RoundingMode.HALF_UP));
            rev.setUnitCost(m.unitCost().setScale(6, RoundingMode.HALF_UP));
            rev.setCostDelta(m.amount().negate().setScale(2, RoundingMode.HALF_UP));
            rev.setAfterQty(newQty);
            rev.setAfterTotalCost(newTotalCost);
            rev.setAfterAvgCost(newAvg);
            rev.setCreatedBy(ctx.memberId());
            rev.setCreatedAt(now);
            ledgerMapper.insert(rev);
        }
    }

    public List<InvStockBalance> listBalances() {
        TenantContext ctx = TenantContextHolder.require();
        return balanceMapper.selectList(new LambdaQueryWrapper<InvStockBalance>()
                .eq(InvStockBalance::getBookId, ctx.bookId())
                .orderByAsc(InvStockBalance::getWarehouseId, InvStockBalance::getSkuId));
    }

    public static boolean isCostAbnormal(BigDecimal qty, BigDecimal totalCost) {
        return (qty.compareTo(BigDecimal.ZERO) == 0 && totalCost.compareTo(BigDecimal.ZERO) != 0)
                || (qty.compareTo(BigDecimal.ZERO) > 0 && totalCost.compareTo(BigDecimal.ZERO) < 0);
    }

    private InvStockBalance lockOrCreateBalance(Long tenantId, Long bookId, Long warehouseId, Long skuId, LocalDateTime now) {
        InvStockBalance bal = balanceMapper.selectForUpdate(tenantId, bookId, warehouseId, skuId);
        if (bal != null) {
            return bal;
        }
        InvStockBalance init = new InvStockBalance();
        init.setTenantId(tenantId);
        init.setBookId(bookId);
        init.setWarehouseId(warehouseId);
        init.setSkuId(skuId);
        init.setOnHandQty(BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP));
        init.setTotalCost(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        init.setAvgUnitCost(BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP));
        init.setInTransitQty(BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP));
        init.setReservedQty(BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP));
        init.setLastInUnitCost(BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP));
        init.setCostAbnormalFlag(false);
        init.setVersion(0);
        init.setUpdatedAt(now);
        try {
            balanceMapper.insert(init);
        } catch (DuplicateKeyException ignored) {
            // 并发首次创建同一仓×商品行时重新加锁查询
        }
        return balanceMapper.selectForUpdate(tenantId, bookId, warehouseId, skuId);
    }
}
