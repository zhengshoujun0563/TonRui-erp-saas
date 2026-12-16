package com.shengyitong.erp.purchase.controller;

import com.shengyitong.erp.common.api.ApiResponse;
import com.shengyitong.erp.common.api.PageResult;
import com.shengyitong.erp.finance.entity.FinArApBill;
import com.shengyitong.erp.finance.entity.FinPayment;
import com.shengyitong.erp.purchase.entity.PurOrder;
import com.shengyitong.erp.purchase.entity.PurReceipt;
import com.shengyitong.erp.purchase.entity.PurReturn;
import com.shengyitong.erp.purchase.service.PaymentService;
import com.shengyitong.erp.purchase.service.PurchaseOrderService;
import com.shengyitong.erp.purchase.service.PurchaseReceiptService;
import com.shengyitong.erp.purchase.service.PurchaseReportService;
import com.shengyitong.erp.purchase.service.PurchaseReturnService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class PurchaseController {

    public record OrderLineReq(Long skuId, Long unitId, BigDecimal qty, BigDecimal price, String remark) {}
    public record OrderReq(String docNo, @NotNull LocalDate bizDate, @NotNull Long partnerId, Long warehouseId,
                           String bizType, Long handlerId, LocalDate expectedDate, String receiveCustomer, Long receivePartnerId,
                           String logisticsName, Long logisticsId, String customerAddress, String remark, Integer version,
                           @NotEmpty List<@Valid OrderLineReq> lines) {}

    public record ReceiptLineReq(Long sourceLineId, Long warehouseId, @NotNull Long skuId, Long unitId,
                                 @NotNull BigDecimal qty, @NotNull BigDecimal price, BigDecimal taxRate, String remark) {}
    public record ReceiptReq(String docNo, @NotNull LocalDate bizDate, @NotNull Long partnerId, @NotNull Long warehouseId,
                             Long handlerId, Long sourceOrderId, String invoiceType, String remark, Integer version,
                             @NotEmpty List<@Valid ReceiptLineReq> lines) {}

    public record ReturnLineReq(Long sourceLineId, Long warehouseId, @NotNull Long skuId, Long unitId,
                                @NotNull BigDecimal qty, @NotNull BigDecimal price, BigDecimal taxRate, String remark) {}
    public record ReturnReq(String docNo, @NotNull LocalDate bizDate, @NotNull Long partnerId, @NotNull Long warehouseId,
                            Long handlerId, Long sourceReceiptId, String invoiceType, String remark, Integer version,
                            @NotEmpty List<@Valid ReturnLineReq> lines) {}

    public record AllocReq(Long billId, BigDecimal amount) {}
    public record PaymentReq(String docNo, @NotNull LocalDate bizDate, @NotNull Long partnerId, Long accountId,
                             String paymentKind, @NotNull BigDecimal amount, String remark, Integer version, List<AllocReq> allocs) {}

    private final PurchaseOrderService orderService;
    private final PurchaseReceiptService receiptService;
    private final PurchaseReturnService returnService;
    private final PaymentService paymentService;
    private final PurchaseReportService reportService;

    public PurchaseController(PurchaseOrderService orderService, PurchaseReceiptService receiptService,
                              PurchaseReturnService returnService, PaymentService paymentService,
                              PurchaseReportService reportService) {
        this.orderService = orderService;
        this.receiptService = receiptService;
        this.returnService = returnService;
        this.paymentService = paymentService;
        this.reportService = reportService;
    }

    @GetMapping("/purchase-orders")
    @PreAuthorize("hasAuthority('pur:order:view')")
    public ApiResponse<PageResult<PurOrder>> pageOrders(@RequestParam(defaultValue = "1") long page,
                                                        @RequestParam(defaultValue = "20") long size,
                                                        @RequestParam(required = false) String status) {
        return ApiResponse.ok(orderService.page(page, size, status));
    }

    @GetMapping("/purchase-orders/next-no")
    @PreAuthorize("hasAuthority('pur:order:write')")
    public ApiResponse<Map<String, String>> nextOrderNo(@RequestParam(required = false) LocalDate bizDate) {
        return ApiResponse.ok(orderService.reserveDocNo(bizDate));
    }

    @GetMapping("/purchase-orders/open-lines")
    @PreAuthorize("hasAuthority('pur:receipt:view')")
    public ApiResponse<List<PurchaseOrderService.OpenLine>> openLines(@RequestParam(required = false) Long partnerId) {
        return ApiResponse.ok(orderService.openLines(partnerId));
    }

    @GetMapping("/purchase-orders/{id}")
    @PreAuthorize("hasAuthority('pur:order:view')")
    public ApiResponse<PurchaseOrderService.DocDetail> getOrder(@PathVariable Long id) {
        return ApiResponse.ok(orderService.getDetail(id));
    }

    @PostMapping("/purchase-orders")
    @PreAuthorize("hasAuthority('pur:order:write')")
    public ApiResponse<PurchaseOrderService.DocDetail> createOrder(@Valid @RequestBody OrderReq req) {
        return ApiResponse.ok(orderService.createDraft(toOrder(req)));
    }

    @PutMapping("/purchase-orders/{id}")
    @PreAuthorize("hasAuthority('pur:order:write')")
    public ApiResponse<PurchaseOrderService.DocDetail> updateOrder(@PathVariable Long id, @Valid @RequestBody OrderReq req) {
        return ApiResponse.ok(orderService.updateDraft(id, toOrder(req)));
    }

    @PostMapping("/purchase-orders/{id}/submit")
    @PreAuthorize("hasAuthority('pur:order:write')")
    public ApiResponse<PurchaseOrderService.DocDetail> submitOrder(@PathVariable Long id,
                                                                   @RequestHeader(value = "Idempotency-Key", required = false) String idemKey) {
        return ApiResponse.ok(orderService.submit(id, idemKey));
    }

    @DeleteMapping("/purchase-orders/{id}")
    @PreAuthorize("hasAuthority('pur:order:write')")
    public ApiResponse<Void> deleteOrder(@PathVariable Long id) {
        orderService.deleteDraft(id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/purchase-orders/{id}/post")
    @PreAuthorize("hasAuthority('pur:order:post')")
    public ApiResponse<PurchaseOrderService.DocDetail> postOrder(@PathVariable Long id,
                                                                 @RequestHeader("Idempotency-Key") String idemKey) {
        return ApiResponse.ok(orderService.post(id, idemKey));
    }

    @PostMapping("/purchase-orders/{id}/unpost")
    @PreAuthorize("hasAuthority('pur:order:unpost')")
    public ApiResponse<PurchaseOrderService.DocDetail> unpostOrder(@PathVariable Long id,
                                                                   @RequestHeader("Idempotency-Key") String idemKey) {
        return ApiResponse.ok(orderService.unpost(id, idemKey));
    }

    @GetMapping("/purchase-receipts")
    @PreAuthorize("hasAuthority('pur:receipt:view')")
    public ApiResponse<PageResult<PurReceipt>> pageReceipts(@RequestParam(defaultValue = "1") long page,
                                                            @RequestParam(defaultValue = "20") long size,
                                                            @RequestParam(required = false) String status) {
        return ApiResponse.ok(receiptService.page(page, size, status));
    }

    @GetMapping("/purchase-receipts/{id}")
    @PreAuthorize("hasAuthority('pur:receipt:view')")
    public ApiResponse<PurchaseReceiptService.DocDetail> getReceipt(@PathVariable Long id) {
        return ApiResponse.ok(receiptService.getDetail(id));
    }

    @PostMapping("/purchase-receipts")
    @PreAuthorize("hasAuthority('pur:receipt:write')")
    public ApiResponse<PurchaseReceiptService.DocDetail> createReceipt(@Valid @RequestBody ReceiptReq req) {
        return ApiResponse.ok(receiptService.createDraft(toReceipt(req)));
    }

    @PutMapping("/purchase-receipts/{id}")
    @PreAuthorize("hasAuthority('pur:receipt:write')")
    public ApiResponse<PurchaseReceiptService.DocDetail> updateReceipt(@PathVariable Long id, @Valid @RequestBody ReceiptReq req) {
        return ApiResponse.ok(receiptService.updateDraft(id, toReceipt(req)));
    }

    @PostMapping("/purchase-receipts/{id}/submit")
    @PreAuthorize("hasAuthority('pur:receipt:write')")
    public ApiResponse<PurchaseReceiptService.DocDetail> submitReceipt(@PathVariable Long id,
                                                                       @RequestHeader(value = "Idempotency-Key", required = false) String idemKey) {
        return ApiResponse.ok(receiptService.submit(id, idemKey));
    }

    @DeleteMapping("/purchase-receipts/{id}")
    @PreAuthorize("hasAuthority('pur:receipt:write')")
    public ApiResponse<Void> deleteReceipt(@PathVariable Long id) {
        receiptService.deleteDraft(id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/purchase-receipts/{id}/post")
    @PreAuthorize("hasAuthority('pur:receipt:post')")
    public ApiResponse<PurchaseReceiptService.DocDetail> postReceipt(@PathVariable Long id,
                                                                     @RequestHeader("Idempotency-Key") String idemKey) {
        return ApiResponse.ok(receiptService.post(id, idemKey));
    }

    @PostMapping("/purchase-receipts/{id}/unpost")
    @PreAuthorize("hasAuthority('pur:receipt:unpost')")
    public ApiResponse<PurchaseReceiptService.DocDetail> unpostReceipt(@PathVariable Long id,
                                                                       @RequestHeader("Idempotency-Key") String idemKey) {
        return ApiResponse.ok(receiptService.unpost(id, idemKey));
    }

    @GetMapping("/purchase-returns")
    @PreAuthorize("hasAuthority('pur:return:view')")
    public ApiResponse<PageResult<PurReturn>> pageReturns(@RequestParam(defaultValue = "1") long page,
                                                          @RequestParam(defaultValue = "20") long size,
                                                          @RequestParam(required = false) String status) {
        return ApiResponse.ok(returnService.page(page, size, status));
    }

    @GetMapping("/purchase-returns/{id}")
    @PreAuthorize("hasAuthority('pur:return:view')")
    public ApiResponse<PurchaseReturnService.DocDetail> getReturn(@PathVariable Long id) {
        return ApiResponse.ok(returnService.getDetail(id));
    }

    @PostMapping("/purchase-returns")
    @PreAuthorize("hasAuthority('pur:return:write')")
    public ApiResponse<PurchaseReturnService.DocDetail> createReturn(@Valid @RequestBody ReturnReq req) {
        return ApiResponse.ok(returnService.createDraft(toReturn(req)));
    }

    @PutMapping("/purchase-returns/{id}")
    @PreAuthorize("hasAuthority('pur:return:write')")
    public ApiResponse<PurchaseReturnService.DocDetail> updateReturn(@PathVariable Long id, @Valid @RequestBody ReturnReq req) {
        return ApiResponse.ok(returnService.updateDraft(id, toReturn(req)));
    }

    @PostMapping("/purchase-returns/{id}/submit")
    @PreAuthorize("hasAuthority('pur:return:write')")
    public ApiResponse<PurchaseReturnService.DocDetail> submitReturn(@PathVariable Long id,
                                                                     @RequestHeader(value = "Idempotency-Key", required = false) String idemKey) {
        return ApiResponse.ok(returnService.submit(id, idemKey));
    }

    @DeleteMapping("/purchase-returns/{id}")
    @PreAuthorize("hasAuthority('pur:return:write')")
    public ApiResponse<Void> deleteReturn(@PathVariable Long id) {
        returnService.deleteDraft(id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/purchase-returns/{id}/post")
    @PreAuthorize("hasAuthority('pur:return:post')")
    public ApiResponse<PurchaseReturnService.DocDetail> postReturn(@PathVariable Long id,
                                                                   @RequestHeader("Idempotency-Key") String idemKey) {
        return ApiResponse.ok(returnService.post(id, idemKey));
    }

    @PostMapping("/purchase-returns/{id}/unpost")
    @PreAuthorize("hasAuthority('pur:return:unpost')")
    public ApiResponse<PurchaseReturnService.DocDetail> unpostReturn(@PathVariable Long id,
                                                                     @RequestHeader("Idempotency-Key") String idemKey) {
        return ApiResponse.ok(returnService.unpost(id, idemKey));
    }

    @GetMapping("/payments")
    @PreAuthorize("hasAuthority('fin:payment:view')")
    public ApiResponse<PageResult<FinPayment>> pagePayments(@RequestParam(defaultValue = "1") long page,
                                                            @RequestParam(defaultValue = "20") long size,
                                                            @RequestParam(required = false) String status) {
        return ApiResponse.ok(paymentService.page(page, size, status));
    }

    @GetMapping("/payments/open-bills")
    @PreAuthorize("hasAuthority('fin:payment:view')")
    public ApiResponse<List<FinArApBill>> openBills(@RequestParam Long partnerId) {
        return ApiResponse.ok(paymentService.openBills(partnerId));
    }

    @GetMapping("/payments/{id}")
    @PreAuthorize("hasAuthority('fin:payment:view')")
    public ApiResponse<PaymentService.DocDetail> getPayment(@PathVariable Long id) {
        return ApiResponse.ok(paymentService.getDetail(id));
    }

    @PostMapping("/payments")
    @PreAuthorize("hasAuthority('fin:payment:write')")
    public ApiResponse<PaymentService.DocDetail> createPayment(@Valid @RequestBody PaymentReq req) {
        return ApiResponse.ok(paymentService.createDraft(toPayment(req)));
    }

    @PutMapping("/payments/{id}")
    @PreAuthorize("hasAuthority('fin:payment:write')")
    public ApiResponse<PaymentService.DocDetail> updatePayment(@PathVariable Long id, @Valid @RequestBody PaymentReq req) {
        return ApiResponse.ok(paymentService.updateDraft(id, toPayment(req)));
    }

    @PostMapping("/payments/{id}/submit")
    @PreAuthorize("hasAuthority('fin:payment:write')")
    public ApiResponse<PaymentService.DocDetail> submitPayment(@PathVariable Long id,
                                                               @RequestHeader(value = "Idempotency-Key", required = false) String idemKey) {
        return ApiResponse.ok(paymentService.submit(id, idemKey));
    }

    @DeleteMapping("/payments/{id}")
    @PreAuthorize("hasAuthority('fin:payment:write')")
    public ApiResponse<Void> deletePayment(@PathVariable Long id) {
        paymentService.deleteDraft(id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/payments/{id}/post")
    @PreAuthorize("hasAuthority('fin:payment:post')")
    public ApiResponse<PaymentService.DocDetail> postPayment(@PathVariable Long id,
                                                             @RequestHeader("Idempotency-Key") String idemKey) {
        return ApiResponse.ok(paymentService.post(id, idemKey));
    }

    @PostMapping("/payments/{id}/unpost")
    @PreAuthorize("hasAuthority('fin:payment:unpost')")
    public ApiResponse<PaymentService.DocDetail> unpostPayment(@PathVariable Long id,
                                                               @RequestHeader("Idempotency-Key") String idemKey) {
        return ApiResponse.ok(paymentService.unpost(id, idemKey));
    }

    @GetMapping("/purchase/execution")
    @PreAuthorize("hasAuthority('pur:report:view')")
    public ApiResponse<List<PurchaseReportService.ExecutionRow>> execution(@RequestParam(required = false) Long partnerId) {
        return ApiResponse.ok(reportService.execution(partnerId));
    }

    @GetMapping("/purchase/receipt-summary")
    @PreAuthorize("hasAuthority('pur:report:view')")
    public ApiResponse<List<PurchaseReportService.SkuSummaryRow>> receiptSummary() {
        return ApiResponse.ok(reportService.receiptSummary());
    }

    @GetMapping("/finance/supplier-statement")
    @PreAuthorize("hasAuthority('pur:report:view')")
    public ApiResponse<PurchaseReportService.Statement> statement(@RequestParam Long partnerId) {
        return ApiResponse.ok(reportService.statement(partnerId));
    }

    private static PurchaseOrderService.SaveInput toOrder(OrderReq req) {
        return new PurchaseOrderService.SaveInput(req.docNo(), req.bizDate(), req.partnerId(), req.warehouseId(), req.bizType(), req.handlerId(),
                req.expectedDate(), req.receiveCustomer(), req.receivePartnerId(), req.logisticsName(), req.logisticsId(), req.customerAddress(),
                req.remark(), req.version(), req.lines().stream()
                .map(l -> new PurchaseOrderService.LineInput(l.skuId(), l.unitId(), l.qty(), l.price(), l.remark())).toList());
    }

    private static PurchaseReceiptService.SaveInput toReceipt(ReceiptReq req) {
        return new PurchaseReceiptService.SaveInput(req.docNo(), req.bizDate(), req.partnerId(), req.warehouseId(), req.handlerId(),
                req.sourceOrderId(), req.invoiceType(), req.remark(), req.version(), req.lines().stream()
                .map(l -> new PurchaseReceiptService.LineInput(l.sourceLineId(), l.warehouseId(), l.skuId(), l.unitId(), l.qty(), l.price(), l.taxRate(), l.remark())).toList());
    }

    private static PurchaseReturnService.SaveInput toReturn(ReturnReq req) {
        return new PurchaseReturnService.SaveInput(req.docNo(), req.bizDate(), req.partnerId(), req.warehouseId(), req.handlerId(),
                req.sourceReceiptId(), req.invoiceType(), req.remark(), req.version(), req.lines().stream()
                .map(l -> new PurchaseReturnService.LineInput(l.sourceLineId(), l.warehouseId(), l.skuId(), l.unitId(), l.qty(), l.price(), l.taxRate(), l.remark())).toList());
    }

    private static PaymentService.SaveInput toPayment(PaymentReq req) {
        List<PaymentService.AllocInput> allocs = req.allocs() == null ? List.of() : req.allocs().stream()
                .map(a -> new PaymentService.AllocInput(a.billId(), a.amount())).toList();
        return new PaymentService.SaveInput(req.docNo(), req.bizDate(), req.partnerId(), req.accountId(), req.paymentKind(),
                req.amount(), req.remark(), req.version(), allocs);
    }
}
