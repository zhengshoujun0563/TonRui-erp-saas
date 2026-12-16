package com.shengyitong.erp.purchase.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.shengyitong.erp.common.context.TenantContext;
import com.shengyitong.erp.common.context.TenantContextHolder;
import com.shengyitong.erp.finance.entity.FinArApBill;
import com.shengyitong.erp.finance.entity.FinPartnerBalance;
import com.shengyitong.erp.finance.entity.FinPayment;
import com.shengyitong.erp.finance.entity.FinPaymentAlloc;
import com.shengyitong.erp.finance.mapper.FinArApBillMapper;
import com.shengyitong.erp.finance.mapper.FinPartnerBalanceMapper;
import com.shengyitong.erp.finance.mapper.FinPaymentAllocMapper;
import com.shengyitong.erp.finance.mapper.FinPaymentMapper;
import com.shengyitong.erp.master.entity.MstSku;
import com.shengyitong.erp.master.mapper.MstSkuMapper;
import com.shengyitong.erp.platform.service.DataScopeService;
import com.shengyitong.erp.purchase.PurchaseAmounts;
import com.shengyitong.erp.purchase.entity.PurOrder;
import com.shengyitong.erp.purchase.entity.PurOrderLine;
import com.shengyitong.erp.purchase.entity.PurReceiptLine;
import com.shengyitong.erp.purchase.entity.PurReturn;
import com.shengyitong.erp.purchase.entity.PurReturnLine;
import com.shengyitong.erp.purchase.mapper.PurOrderLineMapper;
import com.shengyitong.erp.purchase.mapper.PurOrderMapper;
import com.shengyitong.erp.purchase.mapper.PurReceiptLineMapper;
import com.shengyitong.erp.purchase.mapper.PurReceiptMapper;
import com.shengyitong.erp.purchase.entity.PurReceipt;
import com.shengyitong.erp.purchase.mapper.PurReturnLineMapper;
import com.shengyitong.erp.purchase.mapper.PurReturnMapper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class PurchaseReportService {

    public record ExecutionRow(Long orderId, String orderNo, LocalDate bizDate, Long partnerId, String status,
                               Long skuId, String skuCode, String skuName, BigDecimal orderQty, BigDecimal receivedQty,
                               BigDecimal openQty, BigDecimal price, BigDecimal amount) {}

    public record SkuSummaryRow(Long skuId, String skuCode, String skuName, BigDecimal receiptQty, BigDecimal receiptAmount,
                                BigDecimal returnQty, BigDecimal returnAmount) {}

    public record StatementRow(LocalDate bizDate, String docType, String docNo, String summary,
                               BigDecimal apDelta, BigDecimal apBalance, BigDecimal prepayDelta) {}

    public record Statement(Long partnerId, BigDecimal apBalance, BigDecimal preApBalance, List<StatementRow> rows) {}

    private final PurOrderMapper orderMapper;
    private final PurOrderLineMapper orderLineMapper;
    private final PurReceiptMapper receiptMapper;
    private final PurReceiptLineMapper receiptLineMapper;
    private final PurReturnMapper returnMapper;
    private final PurReturnLineMapper returnLineMapper;
    private final FinArApBillMapper billMapper;
    private final FinPaymentMapper paymentMapper;
    private final FinPaymentAllocMapper allocMapper;
    private final FinPartnerBalanceMapper partnerBalanceMapper;
    private final MstSkuMapper skuMapper;
    private final PurchaseAccess purchaseAccess;

    public PurchaseReportService(PurOrderMapper orderMapper, PurOrderLineMapper orderLineMapper,
                                 PurReceiptMapper receiptMapper, PurReceiptLineMapper receiptLineMapper,
                                 PurReturnMapper returnMapper, PurReturnLineMapper returnLineMapper,
                                 FinArApBillMapper billMapper, FinPaymentMapper paymentMapper,
                                 FinPaymentAllocMapper allocMapper, FinPartnerBalanceMapper partnerBalanceMapper,
                                 MstSkuMapper skuMapper, PurchaseAccess purchaseAccess) {
        this.orderMapper = orderMapper;
        this.orderLineMapper = orderLineMapper;
        this.receiptMapper = receiptMapper;
        this.receiptLineMapper = receiptLineMapper;
        this.returnMapper = returnMapper;
        this.returnLineMapper = returnLineMapper;
        this.billMapper = billMapper;
        this.paymentMapper = paymentMapper;
        this.allocMapper = allocMapper;
        this.partnerBalanceMapper = partnerBalanceMapper;
        this.skuMapper = skuMapper;
        this.purchaseAccess = purchaseAccess;
    }

    public List<ExecutionRow> execution(Long partnerId) {
        TenantContext ctx = TenantContextHolder.require();
        boolean showPrice = ctx.canViewPurchasePrice();
        List<PurOrder> orders = orderMapper.selectList(new LambdaQueryWrapper<PurOrder>()
                .eq(PurOrder::getBookId, ctx.bookId())
                .isNull(PurOrder::getDeletedAt)
                .in(PurOrder::getStatus, List.of("POSTED", "CLOSED"))
                .eq(partnerId != null, PurOrder::getPartnerId, partnerId)
                .orderByAsc(PurOrder::getBizDate));
        List<ExecutionRow> rows = new ArrayList<>();
        for (PurOrder order : orders) {
            if (purchaseAccess.access(order.getCreatedBy(), List.of(order.getWarehouseId()), order.getPartnerId()) == DataScopeService.DocAccess.HIDDEN) {
                continue;
            }
            for (PurOrderLine line : orderLineMapper.selectList(new LambdaQueryWrapper<PurOrderLine>()
                    .eq(PurOrderLine::getBookId, ctx.bookId()).eq(PurOrderLine::getDocId, order.getId()))) {
                MstSku sku = skuMapper.selectById(line.getSkuId());
                BigDecimal open = PurchaseAmounts.qty(line.getQty()).subtract(PurchaseAmounts.qty(line.getReceivedQty()));
                rows.add(new ExecutionRow(order.getId(), order.getDocNo(), order.getBizDate(), order.getPartnerId(), order.getStatus(),
                        line.getSkuId(), sku == null ? "" : sku.getSkuCode(), sku == null ? "" : sku.getSkuName(),
                        line.getQty(), line.getReceivedQty(), open,
                        showPrice ? line.getPrice() : null, showPrice ? line.getAmount() : null));
            }
        }
        return rows;
    }

    public List<SkuSummaryRow> receiptSummary() {
        TenantContext ctx = TenantContextHolder.require();
        boolean showPrice = ctx.canViewPurchasePrice();
        Map<Long, BigDecimal[]> agg = new LinkedHashMap<>();
        List<PurReceipt> receipts = receiptMapper.selectList(new LambdaQueryWrapper<PurReceipt>()
                .eq(PurReceipt::getBookId, ctx.bookId()).eq(PurReceipt::getStatus, "POSTED").isNull(PurReceipt::getDeletedAt));
        for (PurReceipt receipt : receipts) {
            List<PurReceiptLine> lines = receiptLineMapper.selectList(new LambdaQueryWrapper<PurReceiptLine>()
                    .eq(PurReceiptLine::getBookId, ctx.bookId()).eq(PurReceiptLine::getDocId, receipt.getId()));
            if (purchaseAccess.access(receipt.getCreatedBy(), lines.stream().map(PurReceiptLine::getWarehouseId).toList(), receipt.getPartnerId())
                    == DataScopeService.DocAccess.HIDDEN) {
                continue;
            }
            for (PurReceiptLine line : lines) {
                BigDecimal[] box = agg.computeIfAbsent(line.getSkuId(), id -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
                box[0] = box[0].add(PurchaseAmounts.qty(line.getQty()));
                box[1] = box[1].add(PurchaseAmounts.money(line.getAmount()));
            }
        }
        List<PurReturn> returns = returnMapper.selectList(new LambdaQueryWrapper<PurReturn>()
                .eq(PurReturn::getBookId, ctx.bookId()).eq(PurReturn::getStatus, "POSTED").isNull(PurReturn::getDeletedAt));
        for (PurReturn ret : returns) {
            if (purchaseAccess.access(ret.getCreatedBy(), List.of(ret.getWarehouseId()), ret.getPartnerId()) == DataScopeService.DocAccess.HIDDEN) {
                continue;
            }
            for (PurReturnLine line : returnLineMapper.selectList(new LambdaQueryWrapper<PurReturnLine>()
                    .eq(PurReturnLine::getBookId, ctx.bookId()).eq(PurReturnLine::getDocId, ret.getId()))) {
                BigDecimal[] box = agg.computeIfAbsent(line.getSkuId(), id -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
                box[2] = box[2].add(PurchaseAmounts.qty(line.getQty()));
                box[3] = box[3].add(PurchaseAmounts.money(line.getAmount()));
            }
        }
        List<SkuSummaryRow> rows = new ArrayList<>();
        for (Map.Entry<Long, BigDecimal[]> entry : agg.entrySet()) {
            MstSku sku = skuMapper.selectById(entry.getKey());
            BigDecimal[] box = entry.getValue();
            rows.add(new SkuSummaryRow(entry.getKey(), sku == null ? "" : sku.getSkuCode(), sku == null ? "" : sku.getSkuName(),
                    box[0], showPrice ? box[1] : null, box[2], showPrice ? box[3] : null));
        }
        return rows;
    }

    public Statement statement(Long partnerId) {
        TenantContext ctx = TenantContextHolder.require();
        purchaseAccess.assertCanCreatePayment(partnerId);
        boolean showPrice = ctx.canViewPurchasePrice();
        List<Event> events = new ArrayList<>();
        List<FinArApBill> bills = billMapper.selectList(new LambdaQueryWrapper<FinArApBill>()
                .eq(FinArApBill::getBookId, ctx.bookId())
                .eq(FinArApBill::getPartnerId, partnerId)
                .eq(FinArApBill::getBillType, "AP")
                .ne(FinArApBill::getStatus, "CANCELLED"));
        for (FinArApBill bill : bills) {
            String summary = "INIT".equals(bill.getSourceDocType()) ? "期初应付" : "进货";
            events.add(new Event(bill.getBizDate(), 1, bill.getSourceDocNo(), summary, PurchaseAmounts.money(bill.getOriginalAmount()), BigDecimal.ZERO));
        }
        List<PurReturn> returns = returnMapper.selectList(new LambdaQueryWrapper<PurReturn>()
                .eq(PurReturn::getBookId, ctx.bookId())
                .eq(PurReturn::getPartnerId, partnerId)
                .eq(PurReturn::getStatus, "POSTED")
                .isNull(PurReturn::getDeletedAt));
        for (PurReturn ret : returns) {
            events.add(new Event(ret.getBizDate(), 2, ret.getDocNo(), "进货退货", PurchaseAmounts.money(ret.getApReduced()).negate(), BigDecimal.ZERO));
            if (PurchaseAmounts.money(ret.getPrepayAdded()).compareTo(BigDecimal.ZERO) > 0) {
                events.add(new Event(ret.getBizDate(), 3, ret.getDocNo(), "退货转预付", BigDecimal.ZERO.setScale(2), PurchaseAmounts.money(ret.getPrepayAdded())));
            }
        }
        List<FinPayment> payments = paymentMapper.selectList(new LambdaQueryWrapper<FinPayment>()
                .eq(FinPayment::getBookId, ctx.bookId())
                .eq(FinPayment::getPartnerId, partnerId)
                .eq(FinPayment::getStatus, "POSTED")
                .isNull(FinPayment::getDeletedAt));
        for (FinPayment payment : payments) {
            if ("PREPAY_OFFSET".equals(payment.getPaymentKind())) {
                events.add(new Event(payment.getBizDate(), 5, payment.getDocNo(), "预付冲应付",
                        PurchaseAmounts.money(payment.getAmount()).negate(), PurchaseAmounts.money(payment.getAmount()).negate()));
                continue;
            }
            List<FinPaymentAlloc> allocs = allocMapper.selectList(new LambdaQueryWrapper<FinPaymentAlloc>()
                    .eq(FinPaymentAlloc::getBookId, ctx.bookId()).eq(FinPaymentAlloc::getPaymentId, payment.getId()));
            for (FinPaymentAlloc alloc : allocs) {
                events.add(new Event(payment.getBizDate(), 4, payment.getDocNo(), "付款核销",
                        PurchaseAmounts.money(alloc.getAmount()).negate(), BigDecimal.ZERO.setScale(2)));
            }
            if (PurchaseAmounts.money(payment.getPrepayAmount()).compareTo(BigDecimal.ZERO) > 0) {
                events.add(new Event(payment.getBizDate(), 4, payment.getDocNo(), "付款转预付",
                        BigDecimal.ZERO.setScale(2), PurchaseAmounts.money(payment.getPrepayAmount())));
            }
        }
        events.sort(Comparator.comparing(Event::date).thenComparingInt(Event::seq).thenComparing(Event::docNo));
        BigDecimal ap = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        List<StatementRow> rows = new ArrayList<>();
        for (Event event : events) {
            ap = ap.add(event.apDelta()).setScale(2, RoundingMode.HALF_UP);
            rows.add(new StatementRow(event.date(), event.summary(), event.docNo(), event.summary(),
                    showPrice ? event.apDelta() : null, showPrice ? ap : null, showPrice ? event.prepayDelta() : null));
        }
        FinPartnerBalance bal = partnerBalanceMapper.selectOne(new LambdaQueryWrapper<FinPartnerBalance>()
                .eq(FinPartnerBalance::getBookId, ctx.bookId()).eq(FinPartnerBalance::getPartnerId, partnerId));
        BigDecimal apBal = bal == null || !showPrice ? null : bal.getApBalance();
        BigDecimal pre = bal == null || !showPrice ? null : bal.getPreApBalance();
        return new Statement(partnerId, apBal, pre, rows);
    }

    private record Event(LocalDate date, int seq, String docNo, String summary, BigDecimal apDelta, BigDecimal prepayDelta) {}
}
