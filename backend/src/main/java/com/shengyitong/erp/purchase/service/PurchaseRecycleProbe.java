package com.shengyitong.erp.purchase.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.shengyitong.erp.document.service.RecycleScopeProbe;
import com.shengyitong.erp.finance.entity.FinPayment;
import com.shengyitong.erp.finance.mapper.FinPaymentMapper;
import com.shengyitong.erp.platform.service.DataScopeService;
import com.shengyitong.erp.purchase.entity.PurOrder;
import com.shengyitong.erp.purchase.entity.PurReceipt;
import com.shengyitong.erp.purchase.entity.PurReceiptLine;
import com.shengyitong.erp.purchase.entity.PurReturn;
import com.shengyitong.erp.purchase.mapper.PurOrderMapper;
import com.shengyitong.erp.purchase.mapper.PurReceiptLineMapper;
import com.shengyitong.erp.purchase.mapper.PurReceiptMapper;
import com.shengyitong.erp.purchase.mapper.PurReturnMapper;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class PurchaseRecycleProbe implements RecycleScopeProbe {

    private final PurOrderMapper orderMapper;
    private final PurReceiptMapper receiptMapper;
    private final PurReceiptLineMapper receiptLineMapper;
    private final PurReturnMapper returnMapper;
    private final FinPaymentMapper paymentMapper;
    private final PurchaseAccess purchaseAccess;

    public PurchaseRecycleProbe(PurOrderMapper orderMapper, PurReceiptMapper receiptMapper,
                                PurReceiptLineMapper receiptLineMapper, PurReturnMapper returnMapper,
                                FinPaymentMapper paymentMapper, PurchaseAccess purchaseAccess) {
        this.orderMapper = orderMapper;
        this.receiptMapper = receiptMapper;
        this.receiptLineMapper = receiptLineMapper;
        this.returnMapper = returnMapper;
        this.paymentMapper = paymentMapper;
        this.purchaseAccess = purchaseAccess;
    }

    @Override
    public boolean supports(String docType) {
        return "PO".equals(docType) || "PUR_RECEIPT".equals(docType) || "PUR_RETURN".equals(docType)
                || "FIN_PAYMENT".equals(docType) || "FIN_PRE_AP_OFFSET".equals(docType);
    }

    @Override
    public DataScopeService.DocAccess assess(Long bookId, Long docId) {
        return switch (docTypeOf(bookId, docId)) {
            case "PO" -> {
                PurOrder header = orderMapper.selectOne(new LambdaQueryWrapper<PurOrder>()
                        .eq(PurOrder::getBookId, bookId).eq(PurOrder::getId, docId));
                yield header == null ? DataScopeService.DocAccess.HIDDEN
                        : purchaseAccess.access(header.getCreatedBy(), List.of(header.getWarehouseId()), header.getPartnerId());
            }
            case "PUR_RECEIPT" -> {
                PurReceipt header = receiptMapper.selectOne(new LambdaQueryWrapper<PurReceipt>()
                        .eq(PurReceipt::getBookId, bookId).eq(PurReceipt::getId, docId));
                if (header == null) {
                    yield DataScopeService.DocAccess.HIDDEN;
                }
                List<Long> warehouses = new ArrayList<>();
                warehouses.add(header.getWarehouseId());
                receiptLineMapper.selectList(new LambdaQueryWrapper<PurReceiptLine>()
                                .eq(PurReceiptLine::getBookId, bookId).eq(PurReceiptLine::getDocId, docId))
                        .forEach(line -> warehouses.add(line.getWarehouseId()));
                yield purchaseAccess.access(header.getCreatedBy(), warehouses, header.getPartnerId());
            }
            case "PUR_RETURN" -> {
                PurReturn header = returnMapper.selectOne(new LambdaQueryWrapper<PurReturn>()
                        .eq(PurReturn::getBookId, bookId).eq(PurReturn::getId, docId));
                yield header == null ? DataScopeService.DocAccess.HIDDEN
                        : purchaseAccess.access(header.getCreatedBy(), List.of(header.getWarehouseId()), header.getPartnerId());
            }
            case "FIN_PAYMENT", "FIN_PRE_AP_OFFSET" -> {
                FinPayment header = paymentMapper.selectOne(new LambdaQueryWrapper<FinPayment>()
                        .eq(FinPayment::getBookId, bookId).eq(FinPayment::getId, docId));
                yield header == null ? DataScopeService.DocAccess.HIDDEN
                        : purchaseAccess.access(header.getCreatedBy(), List.of(), header.getPartnerId());
            }
            default -> DataScopeService.DocAccess.HIDDEN;
        };
    }

    private String docTypeOf(Long bookId, Long docId) {
        if (orderMapper.selectCount(new LambdaQueryWrapper<PurOrder>().eq(PurOrder::getBookId, bookId).eq(PurOrder::getId, docId)) > 0) {
            return "PO";
        }
        if (receiptMapper.selectCount(new LambdaQueryWrapper<PurReceipt>().eq(PurReceipt::getBookId, bookId).eq(PurReceipt::getId, docId)) > 0) {
            return "PUR_RECEIPT";
        }
        if (returnMapper.selectCount(new LambdaQueryWrapper<PurReturn>().eq(PurReturn::getBookId, bookId).eq(PurReturn::getId, docId)) > 0) {
            return "PUR_RETURN";
        }
        FinPayment payment = paymentMapper.selectOne(new LambdaQueryWrapper<FinPayment>()
                .eq(FinPayment::getBookId, bookId).eq(FinPayment::getId, docId));
        if (payment == null) {
            return "";
        }
        return "PREPAY_OFFSET".equals(payment.getPaymentKind()) ? "FIN_PRE_AP_OFFSET" : "FIN_PAYMENT";
    }
}
