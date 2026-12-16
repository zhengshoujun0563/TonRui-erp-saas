package com.shengyitong.erp.inventory.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.shengyitong.erp.common.api.BizException;
import com.shengyitong.erp.common.api.ErrorCode;
import com.shengyitong.erp.common.context.TenantContext;
import com.shengyitong.erp.common.context.TenantContextHolder;
import com.shengyitong.erp.inventory.entity.InvStockBalance;
import com.shengyitong.erp.inventory.entity.InvStockLedger;
import com.shengyitong.erp.inventory.mapper.InvStockBalanceMapper;
import com.shengyitong.erp.inventory.mapper.InvStockLedgerMapper;
import com.shengyitong.erp.platform.service.DataScopeService;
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
    private final DataScopeService dataScopeService;

    public StockLedgerService(InvStockBalanceMapper balanceMapper, InvStockLedgerMapper ledgerMapper,
                              DataScopeService dataScopeService) {
        this.balanceMapper = balanceMapper;
        this.ledgerMapper = ledgerMapper;
        this.dataScopeService = dataScopeService;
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
        List<InvStockBalance> rows = balanceMapper.selectList(new LambdaQueryWrapper<InvStockBalance>()
                .eq(InvStockBalance::getBookId, ctx.bookId())
                .orderByAsc(InvStockBalance::getWarehouseId, InvStockBalance::getSkuId));
        List<InvStockBalance> visible = rows.stream()
                .filter(row -> dataScopeService.warehouseAllowed(row.getWarehouseId()))
                .toList();
        if (!ctx.canViewInventoryCost()) {
            for (InvStockBalance row : visible) {
                row.setTotalCost(null);
                row.setAvgUnitCost(null);
                row.setLastInUnitCost(null);
            }
        }
        return visible;
    }

    public void adjustInTransit(List<InboundMutation> lines) {
        TenantContext ctx = TenantContextHolder.require();
        List<InboundMutation> ordered = lines.stream()
                .sorted(Comparator.comparing(InboundMutation::warehouseId).thenComparing(InboundMutation::skuId))
                .toList();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        for (InboundMutation line : ordered) {
            InvStockBalance bal = lockOrCreateBalance(ctx.tenantId(), ctx.bookId(), line.warehouseId(), line.skuId(), now);
            BigDecimal current = bal.getInTransitQty() == null ? BigDecimal.ZERO : bal.getInTransitQty();
            BigDecimal next = current.add(line.qty()).setScale(4, RoundingMode.HALF_UP);
            if (next.compareTo(BigDecimal.ZERO) < 0) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, "采购在途数量不足，不能回退");
            }
            bal.setInTransitQty(next);
            bal.setUpdatedAt(now);
            balanceMapper.updateById(bal);
        }
    }

    /** 进货退货按退货成本口径核减库存，不按当前均价结转。 */
    public void postPricedOutbound(LocalDate bizDate, String docType, Long docId, String docNo, List<InboundMutation> lines) {
        applyPricedOutbound(bizDate, docType, docId, docNo, lines, false, null);
    }

    public void reversePricedOutbound(LocalDate bizDate, String docType, Long docId, String docNo,
                                      LocalDateTime originalPostedAt, List<InboundMutation> lines) {
        applyPricedOutbound(bizDate, docType + "_UNPOST", docId, docNo, lines, true, originalPostedAt);
    }

    private void applyPricedOutbound(LocalDate bizDate, String docType, Long docId, String docNo,
                                     List<InboundMutation> lines, boolean reverse, LocalDateTime originalPostedAt) {
        TenantContext ctx = TenantContextHolder.require();
        List<InboundMutation> ordered = lines.stream()
                .sorted(Comparator.comparing(InboundMutation::warehouseId).thenComparing(InboundMutation::skuId))
                .toList();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        for (InboundMutation line : ordered) {
            if (reverse) {
                Long later = ledgerMapper.selectCount(new LambdaQueryWrapper<InvStockLedger>()
                        .eq(InvStockLedger::getBookId, ctx.bookId())
                        .eq(InvStockLedger::getWarehouseId, line.warehouseId())
                        .eq(InvStockLedger::getSkuId, line.skuId())
                        .gt(InvStockLedger::getCreatedAt, originalPostedAt));
                if (later != null && later > 0) {
                    throw new BizException(ErrorCode.ERR_UNPOST_SUBSEQUENT_OUTBOUND);
                }
            }
            InvStockBalance bal = lockOrCreateBalance(ctx.tenantId(), ctx.bookId(), line.warehouseId(), line.skuId(), now);
            BigDecimal qty = line.qty().setScale(4, RoundingMode.HALF_UP);
            BigDecimal amount = line.amount().setScale(2, RoundingMode.HALF_UP);
            BigDecimal newQty = (reverse ? bal.getOnHandQty().add(qty) : bal.getOnHandQty().subtract(qty)).setScale(4, RoundingMode.HALF_UP);
            if (newQty.compareTo(BigDecimal.ZERO) < 0) {
                throw new BizException(reverse ? ErrorCode.ERR_UNPOST_CAUSES_NEGATIVE_STOCK : ErrorCode.ERR_NEGATIVE_STOCK);
            }
            BigDecimal newTotal = (reverse ? bal.getTotalCost().add(amount) : bal.getTotalCost().subtract(amount)).setScale(2, RoundingMode.HALF_UP);
            if (newQty.compareTo(BigDecimal.ZERO) == 0) {
                // 数量归零时保留退价尾差，交给成本异常标记，不在退货时改写成 0
            }
            BigDecimal newAvg = newQty.compareTo(BigDecimal.ZERO) > 0
                    ? newTotal.divide(newQty, 6, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP);
            bal.setOnHandQty(newQty);
            bal.setTotalCost(newTotal);
            bal.setAvgUnitCost(newAvg);
            bal.setCostAbnormalFlag(isCostAbnormal(newQty, newTotal));
            bal.setUpdatedAt(now);
            balanceMapper.updateById(bal);

            InvStockLedger ledger = new InvStockLedger();
            ledger.setTenantId(ctx.tenantId());
            ledger.setBookId(ctx.bookId());
            ledger.setBizDate(bizDate);
            ledger.setDocType(docType);
            ledger.setDocId(docId);
            ledger.setDocNo(docNo);
            ledger.setDocLineId(line.lineId());
            ledger.setWarehouseId(line.warehouseId());
            ledger.setSkuId(line.skuId());
            ledger.setDirection(reverse ? "IN" : "OUT");
            ledger.setQtyDelta((reverse ? qty : qty.negate()).setScale(4, RoundingMode.HALF_UP));
            ledger.setUnitCost(line.unitCost().setScale(6, RoundingMode.HALF_UP));
            ledger.setCostDelta((reverse ? amount : amount.negate()).setScale(2, RoundingMode.HALF_UP));
            ledger.setAfterQty(newQty);
            ledger.setAfterTotalCost(newTotal);
            ledger.setAfterAvgCost(newAvg);
            ledger.setCreatedBy(ctx.memberId());
            ledger.setCreatedAt(now);
            ledgerMapper.insert(ledger);
        }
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
