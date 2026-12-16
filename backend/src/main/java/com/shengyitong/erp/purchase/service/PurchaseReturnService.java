package com.shengyitong.erp.purchase.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.shengyitong.erp.common.api.BizException;
import com.shengyitong.erp.common.api.ErrorCode;
import com.shengyitong.erp.common.api.PageResult;
import com.shengyitong.erp.common.audit.AuditLogService;
import com.shengyitong.erp.common.context.TenantContext;
import com.shengyitong.erp.common.context.TenantContextHolder;
import com.shengyitong.erp.common.idempotency.IdempotencyService;
import com.shengyitong.erp.document.service.DraftRestoreHandler;
import com.shengyitong.erp.document.service.RecycleBinService;
import com.shengyitong.erp.finance.mapper.FinPaymentAllocMapper;
import com.shengyitong.erp.finance.mapper.FinPaymentMapper;
import com.shengyitong.erp.finance.entity.FinPayment;
import com.shengyitong.erp.finance.entity.FinPaymentAlloc;
import com.shengyitong.erp.finance.service.ApReturnMath;
import com.shengyitong.erp.finance.service.FinanceTradeService;
import com.shengyitong.erp.inventory.service.StockLedgerService;
import com.shengyitong.erp.master.entity.MstPartner;
import com.shengyitong.erp.master.entity.MstSku;
import com.shengyitong.erp.master.mapper.MstPartnerMapper;
import com.shengyitong.erp.master.mapper.MstSkuMapper;
import com.shengyitong.erp.platform.service.AuthService;
import com.shengyitong.erp.platform.service.DataScopeService;
import com.shengyitong.erp.platform.service.TenantAdminService;
import com.shengyitong.erp.purchase.PurchaseAmounts;
import com.shengyitong.erp.purchase.entity.PurReceipt;
import com.shengyitong.erp.purchase.entity.PurReceiptLine;
import com.shengyitong.erp.purchase.entity.PurReturn;
import com.shengyitong.erp.purchase.entity.PurReturnLine;
import com.shengyitong.erp.purchase.mapper.PurReceiptLineMapper;
import com.shengyitong.erp.purchase.mapper.PurReceiptMapper;
import com.shengyitong.erp.purchase.mapper.PurReturnLineMapper;
import com.shengyitong.erp.purchase.mapper.PurReturnMapper;
import com.shengyitong.erp.system.service.CodeGeneratorService;
import com.shengyitong.erp.system.service.PendingAuditChecker;
import com.shengyitong.erp.system.service.SystemConfigService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

@Service
public class PurchaseReturnService implements DraftRestoreHandler, PendingAuditChecker {

    public record LineInput(Long sourceLineId, Long warehouseId, Long skuId, Long unitId,
                            BigDecimal qty, BigDecimal price, BigDecimal taxRate, String remark) {}

    public record SaveInput(String docNo, LocalDate bizDate, Long partnerId, Long warehouseId, Long handlerId,
                            Long sourceReceiptId, String invoiceType, String remark, Integer version, List<LineInput> lines) {}

    public record DocDetail(PurReturn header, List<PurReturnLine> lines, boolean partialPermissionReadonly) {}

    private final PurReturnMapper returnMapper;
    private final PurReturnLineMapper lineMapper;
    private final PurReceiptMapper receiptMapper;
    private final PurReceiptLineMapper receiptLineMapper;
    private final FinPaymentMapper paymentMapper;
    private final FinPaymentAllocMapper allocMapper;
    private final MstPartnerMapper partnerMapper;
    private final MstSkuMapper skuMapper;
    private final StockLedgerService stockLedgerService;
    private final FinanceTradeService financeTradeService;
    private final AuthService authService;
    private final TenantAdminService tenantAdminService;
    private final RecycleBinService recycleBinService;
    private final IdempotencyService idempotencyService;
    private final AuditLogService auditLogService;
    private final CodeGeneratorService codeGeneratorService;
    private final ObjectProvider<SystemConfigService> systemConfigServiceProvider;
    private final DataScopeService dataScopeService;
    private final PurchaseAccess purchaseAccess;

    public PurchaseReturnService(PurReturnMapper returnMapper, PurReturnLineMapper lineMapper,
                                 PurReceiptMapper receiptMapper, PurReceiptLineMapper receiptLineMapper,
                                 FinPaymentMapper paymentMapper, FinPaymentAllocMapper allocMapper,
                                 MstPartnerMapper partnerMapper, MstSkuMapper skuMapper,
                                 StockLedgerService stockLedgerService, FinanceTradeService financeTradeService,
                                 AuthService authService, TenantAdminService tenantAdminService,
                                 RecycleBinService recycleBinService, IdempotencyService idempotencyService,
                                 AuditLogService auditLogService, CodeGeneratorService codeGeneratorService,
                                 ObjectProvider<SystemConfigService> systemConfigServiceProvider,
                                 DataScopeService dataScopeService, PurchaseAccess purchaseAccess) {
        this.returnMapper = returnMapper;
        this.lineMapper = lineMapper;
        this.receiptMapper = receiptMapper;
        this.receiptLineMapper = receiptLineMapper;
        this.paymentMapper = paymentMapper;
        this.allocMapper = allocMapper;
        this.partnerMapper = partnerMapper;
        this.skuMapper = skuMapper;
        this.stockLedgerService = stockLedgerService;
        this.financeTradeService = financeTradeService;
        this.authService = authService;
        this.tenantAdminService = tenantAdminService;
        this.recycleBinService = recycleBinService;
        this.idempotencyService = idempotencyService;
        this.auditLogService = auditLogService;
        this.codeGeneratorService = codeGeneratorService;
        this.systemConfigServiceProvider = systemConfigServiceProvider;
        this.dataScopeService = dataScopeService;
        this.purchaseAccess = purchaseAccess;
    }

    @Override
    public boolean supports(String docType) {
        return "PUR_RETURN".equals(docType);
    }

    @Override
    public long countPendingAudit(Long tenantId, Long bookId) {
        Long cnt = returnMapper.selectCount(new LambdaQueryWrapper<PurReturn>()
                .eq(PurReturn::getBookId, bookId)
                .eq(PurReturn::getStatus, "PENDING_AUDIT")
                .isNull(PurReturn::getDeletedAt));
        return cnt == null ? 0L : cnt;
    }

    public PageResult<PurReturn> page(long page, long size, String status) {
        TenantContext ctx = TenantContextHolder.require();
        LambdaQueryWrapper<PurReturn> qw = new LambdaQueryWrapper<PurReturn>()
                .eq(PurReturn::getBookId, ctx.bookId())
                .isNull(PurReturn::getDeletedAt)
                .orderByDesc(PurReturn::getBizDate)
                .orderByDesc(PurReturn::getId);
        if (status != null && !status.isBlank()) {
            qw.eq(PurReturn::getStatus, status);
        }
        if (purchaseAccess.listUnrestricted()) {
            Page<PurReturn> result = returnMapper.selectPage(new Page<>(page, size), qw);
            result.getRecords().forEach(this::maskHeader);
            return new PageResult<>(result.getRecords(), result.getTotal(), page, size);
        }
        List<PurReturn> visible = new ArrayList<>();
        for (PurReturn header : returnMapper.selectList(qw)) {
            DataScopeService.DocAccess access = purchaseAccess.access(header.getCreatedBy(), List.of(header.getWarehouseId()), header.getPartnerId());
            if (access == DataScopeService.DocAccess.HIDDEN) {
                continue;
            }
            if (access == DataScopeService.DocAccess.PARTIAL) {
                header.setTotalAmount(null);
                header.setTotalCost(null);
                header.setTotalQty(null);
            } else {
                maskHeader(header);
            }
            visible.add(header);
        }
        return PurchaseAccess.manualPage(visible, page, size);
    }

    public DocDetail getDetail(Long id) {
        TenantContext ctx = TenantContextHolder.require();
        PurReturn header = requireAlive(ctx.bookId(), id);
        List<PurReturnLine> lines = linesOf(ctx.bookId(), id);
        DataScopeService.DocAccess access = purchaseAccess.access(header.getCreatedBy(), List.of(header.getWarehouseId()), header.getPartnerId());
        if (access == DataScopeService.DocAccess.HIDDEN) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "进货退货单不存在");
        }
        boolean partial = access == DataScopeService.DocAccess.PARTIAL;
        if (partial) {
            header.setTotalAmount(null);
            header.setTotalCost(null);
            header.setTotalQty(null);
        }
        maskLines(header, lines);
        return new DocDetail(header, lines, partial);
    }

    @Transactional
    public DocDetail createDraft(SaveInput input) {
        TenantContext ctx = TenantContextHolder.require();
        assertDocTypeOpen("PUR_RETURN");
        List<PurReturnLine> lines = buildLines(ctx, input);
        purchaseAccess.assertCanCreate(List.of(input.warehouseId()), input.handlerId(), input.partnerId());
        authService.assertDateNotLocked(input.bizDate());
        PurReturn header = newHeader(ctx, input, lines);
        returnMapper.insert(header);
        for (PurReturnLine line : lines) {
            line.setDocId(header.getId());
            lineMapper.insert(line);
        }
        auditLogService.append("PURCHASE", "CREATE", "PUR_RETURN", header.getId(), header.getDocNo(), null, header);
        return maskDetail(new DocDetail(header, lines, false));
    }

    @Transactional
    public DocDetail updateDraft(Long id, SaveInput input) {
        TenantContext ctx = TenantContextHolder.require();
        PurReturn header = returnMapper.selectForUpdate(ctx.tenantId(), ctx.bookId(), id);
        if (header == null || header.getDeletedAt() != null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "进货退货单不存在");
        }
        if (!"DRAFT".equals(header.getStatus())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "仅草稿可修改");
        }
        purchaseAccess.assertMutable(header.getCreatedBy(), List.of(header.getWarehouseId()), header.getPartnerId());
        List<PurReturnLine> lines = buildLines(ctx, input);
        purchaseAccess.assertCanCreate(List.of(input.warehouseId()), input.handlerId(), input.partnerId());
        authService.assertDateNotLocked(input.bizDate());
        if (input.version() != null && !input.version().equals(header.getVersion())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "单据已被他人修改，请刷新后重试");
        }
        fill(header, input, lines);
        header.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        returnMapper.updateById(header);
        lineMapper.delete(new LambdaQueryWrapper<PurReturnLine>().eq(PurReturnLine::getBookId, ctx.bookId()).eq(PurReturnLine::getDocId, id));
        for (PurReturnLine line : lines) {
            line.setDocId(header.getId());
            lineMapper.insert(line);
        }
        auditLogService.append("PURCHASE", "UPDATE", "PUR_RETURN", header.getId(), header.getDocNo(), null, header);
        return maskDetail(new DocDetail(header, lines, false));
    }

    @Transactional
    public DocDetail submit(Long id, String idemKey) {
        assertDocTypeOpen("PUR_RETURN");
        SystemConfigService cfg = systemConfigServiceProvider.getIfAvailable();
        if (cfg == null || !cfg.isAuditEnabled("PUR_RETURN")) {
            return post(id, idemKey);
        }
        TenantContext ctx = TenantContextHolder.require();
        PurReturn header = returnMapper.selectForUpdate(ctx.tenantId(), ctx.bookId(), id);
        if (header == null || header.getDeletedAt() != null || !"DRAFT".equals(header.getStatus())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "仅草稿可提交审核");
        }
        purchaseAccess.assertMutable(header.getCreatedBy(), List.of(header.getWarehouseId()), header.getPartnerId());
        authService.assertDateNotLocked(header.getBizDate());
        header.setStatus("PENDING_AUDIT");
        header.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        returnMapper.updateById(header);
        return getDetail(id);
    }

    @Transactional
    public void deleteDraft(Long id) {
        TenantContext ctx = TenantContextHolder.require();
        PurReturn header = returnMapper.selectForUpdate(ctx.tenantId(), ctx.bookId(), id);
        if (header == null || header.getDeletedAt() != null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "进货退货单不存在");
        }
        if (!"DRAFT".equals(header.getStatus())) {
            throw new BizException(ErrorCode.ERR_POSTED_DOC_DELETE_FORBIDDEN);
        }
        purchaseAccess.assertMutable(header.getCreatedBy(), List.of(header.getWarehouseId()), header.getPartnerId());
        header.setDeletedAt(LocalDateTime.now(ZoneOffset.UTC));
        header.setUpdatedAt(header.getDeletedAt());
        returnMapper.updateById(header);
        recycleBinService.recordDraftDeletion("PURCHASE", "PUR_RETURN", header.getId(), header.getDocNo(), header.getBizDate(), header.getTotalAmount());
    }

    @Transactional
    public DocDetail post(Long id, String idemKey) {
        return idempotencyService.execute(idemKey, "POST_PUR_RETURN_" + id, DocDetail.class, () -> doPost(id));
    }

    @Transactional
    public DocDetail unpost(Long id, String idemKey) {
        return idempotencyService.execute(idemKey, "UNPOST_PUR_RETURN_" + id, DocDetail.class, () -> doUnpost(id));
    }

    private DocDetail doPost(Long id) {
        TenantContext ctx = TenantContextHolder.require();
        assertDocTypeOpen("PUR_RETURN");
        if (!"ENABLED".equals(tenantAdminService.getCurrentBook().getInitStatus())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "账套尚未正式启用，不能过账");
        }
        PurReturn header = returnMapper.selectForUpdate(ctx.tenantId(), ctx.bookId(), id);
        if (header == null || header.getDeletedAt() != null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "进货退货单不存在");
        }
        if (!"DRAFT".equals(header.getStatus()) && !"PENDING_AUDIT".equals(header.getStatus())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "当前单据状态不允许过账: " + header.getStatus());
        }
        List<PurReturnLine> lines = linesOf(ctx.bookId(), id);
        purchaseAccess.assertMutable(header.getCreatedBy(), List.of(header.getWarehouseId()), header.getPartnerId());
        authService.assertDateNotLocked(header.getBizDate());
        SystemConfigService cfg = systemConfigServiceProvider.getIfAvailable();
        boolean requireSource = cfg == null || cfg.flag("pur_return_require_source", true);
        if (requireSource && header.getSourceReceiptId() == null) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "进货退货必须关联原进货单");
        }
        if (header.getSourceReceiptId() != null) {
            consumeReceipt(ctx, header, lines);
        }
        List<StockLedgerService.InboundMutation> outbound = new ArrayList<>();
        for (PurReturnLine line : lines) {
            outbound.add(new StockLedgerService.InboundMutation(line.getId(), line.getWarehouseId(), line.getSkuId(),
                    line.getQty(), PurchaseAmounts.costUnitPrice(line.getCostAmount(), line.getQty()), line.getCostAmount()));
        }
        stockLedgerService.postPricedOutbound(header.getBizDate(), "PUR_RETURN", header.getId(), header.getDocNo(), outbound);
        if (header.getSourceReceiptId() != null) {
            PurReceipt receipt = receiptMapper.selectById(header.getSourceReceiptId());
            ApReturnMath.Result result = financeTradeService.applyPurchaseReturn(receipt.getApBillId(), header.getTotalAmount());
            header.setApReduced(result.apReduced());
            header.setPrepayAdded(result.prepayAdded());
            header.setWrittenOffBefore(result.writtenOffBefore());
        } else {
            financeTradeService.addPrepay(header.getPartnerId(), header.getTotalAmount());
            header.setApReduced(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            header.setPrepayAdded(header.getTotalAmount());
            header.setWrittenOffBefore(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        header.setStatus("POSTED");
        header.setPostedBy(ctx.memberId());
        header.setPostedAt(now);
        header.setUpdatedAt(now);
        returnMapper.updateById(header);
        auditLogService.append("PURCHASE", "POST", "PUR_RETURN", header.getId(), header.getDocNo(), null, header);
        return maskDetail(new DocDetail(header, lines, false));
    }

    private void consumeReceipt(TenantContext ctx, PurReturn header, List<PurReturnLine> lines) {
        PurReceipt receipt = receiptMapper.selectForUpdate(ctx.tenantId(), ctx.bookId(), header.getSourceReceiptId());
        if (receipt == null || !"POSTED".equals(receipt.getStatus())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "来源进货单不存在或未过账");
        }
        if (!receipt.getPartnerId().equals(header.getPartnerId())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "退货供应商与进货单不一致");
        }
        if (receipt.getApBillId() == null) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "来源进货单没有应付单");
        }
        for (PurReturnLine line : lines) {
            if (line.getSourceLineId() == null) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, "退货明细必须指定进货行");
            }
            PurReceiptLine src = receiptLineMapper.selectForUpdate(line.getSourceLineId(), ctx.bookId());
            if (src == null || !receipt.getId().equals(src.getDocId()) || !src.getSkuId().equals(line.getSkuId())) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, "来源进货行不存在或商品不一致");
            }
            BigDecimal next = PurchaseAmounts.qty(src.getReturnedQty()).add(line.getQty());
            if (next.compareTo(src.getQty()) > 0) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, "退货数量超过原进货数量");
            }
            src.setReturnedQty(next);
            receiptLineMapper.updateById(src);
        }
    }

    private DocDetail doUnpost(Long id) {
        TenantContext ctx = TenantContextHolder.require();
        PurReturn header = returnMapper.selectForUpdate(ctx.tenantId(), ctx.bookId(), id);
        if (header == null || header.getDeletedAt() != null || !"POSTED".equals(header.getStatus())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "仅已过账退货单可反审核");
        }
        List<PurReturnLine> lines = linesOf(ctx.bookId(), id);
        purchaseAccess.assertMutable(header.getCreatedBy(), List.of(header.getWarehouseId()), header.getPartnerId());
        authService.assertDateNotLocked(header.getBizDate());
        if (header.getSourceReceiptId() != null) {
            PurReceipt receipt = receiptMapper.selectById(header.getSourceReceiptId());
            assertNoLaterWriteoff(ctx, receipt.getApBillId(), header.getPostedAt());
            financeTradeService.reversePurchaseReturn(receipt.getApBillId(), header.getTotalAmount(),
                    header.getApReduced(), header.getPrepayAdded(), header.getWrittenOffBefore());
            for (PurReturnLine line : lines) {
                PurReceiptLine src = receiptLineMapper.selectForUpdate(line.getSourceLineId(), ctx.bookId());
                if (src != null) {
                    src.setReturnedQty(PurchaseAmounts.qty(src.getReturnedQty()).subtract(line.getQty()).max(BigDecimal.ZERO));
                    receiptLineMapper.updateById(src);
                }
            }
        } else {
            financeTradeService.consumePrepay(header.getPartnerId(), header.getPrepayAdded());
        }
        List<StockLedgerService.InboundMutation> outbound = new ArrayList<>();
        for (PurReturnLine line : lines) {
            outbound.add(new StockLedgerService.InboundMutation(line.getId(), line.getWarehouseId(), line.getSkuId(),
                    line.getQty(), PurchaseAmounts.costUnitPrice(line.getCostAmount(), line.getQty()), line.getCostAmount()));
        }
        stockLedgerService.reversePricedOutbound(header.getBizDate(), "PUR_RETURN", header.getId(), header.getDocNo(), header.getPostedAt(), outbound);
        header.setStatus("DRAFT");
        header.setPostedAt(null);
        header.setPostedBy(null);
        header.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        returnMapper.updateById(header);
        auditLogService.append("PURCHASE", "UNPOST", "PUR_RETURN", header.getId(), header.getDocNo(), null, header);
        return maskDetail(new DocDetail(header, lines, false));
    }

    private void assertNoLaterWriteoff(TenantContext ctx, Long billId, LocalDateTime postedAt) {
        List<FinPaymentAlloc> allocs = allocMapper.selectList(new LambdaQueryWrapper<FinPaymentAlloc>()
                .eq(FinPaymentAlloc::getBookId, ctx.bookId())
                .eq(FinPaymentAlloc::getBillId, billId));
        for (FinPaymentAlloc alloc : allocs) {
            FinPayment payment = paymentMapper.selectById(alloc.getPaymentId());
            if (payment != null && "POSTED".equals(payment.getStatus()) && payment.getPostedAt() != null
                    && !payment.getPostedAt().isBefore(postedAt)) {
                throw new BizException(ErrorCode.ERR_DOC_HAS_WRITEOFF);
            }
        }
    }

    @Override
    public void restoreDraft(Long docId) {
        TenantContext ctx = TenantContextHolder.require();
        PurReturn header = returnMapper.selectOne(new LambdaQueryWrapper<PurReturn>()
                .eq(PurReturn::getBookId, ctx.bookId()).eq(PurReturn::getId, docId));
        if (header == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "进货退货单不存在");
        }
        purchaseAccess.assertMutable(header.getCreatedBy(), List.of(header.getWarehouseId()), header.getPartnerId());
        header.setDeletedAt(null);
        header.setStatus("DRAFT");
        header.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        returnMapper.updateById(header);
    }

    @Override
    public void purgeDraft(Long docId) {
        TenantContext ctx = TenantContextHolder.require();
        PurReturn header = returnMapper.selectOne(new LambdaQueryWrapper<PurReturn>()
                .eq(PurReturn::getBookId, ctx.bookId()).eq(PurReturn::getId, docId));
        if (header == null) {
            return;
        }
        purchaseAccess.assertMutable(header.getCreatedBy(), List.of(header.getWarehouseId()), header.getPartnerId());
        lineMapper.delete(new LambdaQueryWrapper<PurReturnLine>().eq(PurReturnLine::getBookId, ctx.bookId()).eq(PurReturnLine::getDocId, docId));
        returnMapper.deleteById(docId);
    }

    private PurReturn newHeader(TenantContext ctx, SaveInput input, List<PurReturnLine> lines) {
        PurReturn header = new PurReturn();
        header.setTenantId(ctx.tenantId());
        header.setBookId(ctx.bookId());
        header.setDocNo(input.docNo() != null && !input.docNo().isBlank() ? input.docNo().trim()
                : codeGeneratorService.nextCode("DOCUMENT", "PUR_RETURN", input.bizDate()));
        header.setStatus("DRAFT");
        header.setCreatedBy(ctx.memberId());
        header.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
        header.setVersion(0);
        header.setApReduced(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        header.setPrepayAdded(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        header.setWrittenOffBefore(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        fill(header, input, lines);
        header.setUpdatedAt(header.getCreatedAt());
        return header;
    }

    private void fill(PurReturn header, SaveInput input, List<PurReturnLine> lines) {
        String invoice = input.invoiceType() == null || input.invoiceType().isBlank() ? "NONE" : input.invoiceType().trim().toUpperCase();
        header.setBizDate(input.bizDate());
        header.setPartnerId(input.partnerId());
        header.setWarehouseId(input.warehouseId());
        header.setHandlerId(input.handlerId());
        header.setSourceReceiptId(input.sourceReceiptId());
        header.setInvoiceType(invoice);
        header.setRemark(input.remark());
        header.setTotalQty(lines.stream().map(PurReturnLine::getQty).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(4, RoundingMode.HALF_UP));
        header.setTotalAmount(lines.stream().map(PurReturnLine::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP));
        header.setTotalCost(lines.stream().map(PurReturnLine::getCostAmount).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP));
    }

    private List<PurReturnLine> buildLines(TenantContext ctx, SaveInput input) {
        if (input.bizDate() == null || input.partnerId() == null || input.warehouseId() == null || input.lines() == null || input.lines().isEmpty()) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "日期、供应商、仓库和明细不能为空");
        }
        MstPartner partner = partnerMapper.selectById(input.partnerId());
        if (partner == null || (!"SUPPLIER".equals(partner.getPartnerRole()) && !"BOTH".equals(partner.getPartnerRole())) || !"ENABLED".equals(partner.getStatus())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "供应商不存在、已停用或不是供应商");
        }
        dataScopeService.assertWarehouse(input.warehouseId());
        SystemConfigService cfg = systemConfigServiceProvider.getIfAvailable();
        boolean handleTax = cfg == null || cfg.flag("handle_tax", true);
        String invoice = input.invoiceType() == null || input.invoiceType().isBlank() ? "NONE" : input.invoiceType().trim().toUpperCase();
        List<PurReturnLine> lines = new ArrayList<>();
        int no = 1;
        for (LineInput in : input.lines()) {
            MstSku sku = skuMapper.selectById(in.skuId());
            if (sku == null || in.qty() == null || in.qty().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, "退货明细不合法");
            }
            Long warehouseId = in.warehouseId() != null ? in.warehouseId() : input.warehouseId();
            dataScopeService.assertWarehouse(warehouseId);
            BigDecimal price = PurchaseAmounts.price(in.price());
            BigDecimal taxRate = in.taxRate() == null ? BigDecimal.ZERO : in.taxRate();
            BigDecimal amount = PurchaseAmounts.taxInclusive(in.qty(), price);
            PurReturnLine line = new PurReturnLine();
            line.setTenantId(ctx.tenantId());
            line.setBookId(ctx.bookId());
            line.setLineNo(no++);
            line.setSourceLineId(in.sourceLineId());
            line.setWarehouseId(warehouseId);
            line.setSkuId(in.skuId());
            line.setUnitId(in.unitId() != null ? in.unitId() : sku.getBaseUnitId());
            line.setQty(PurchaseAmounts.qty(in.qty()));
            line.setPrice(price);
            line.setTaxRate(taxRate.setScale(2, RoundingMode.HALF_UP));
            line.setAmount(amount);
            line.setCostAmount(PurchaseAmounts.inventoryCost(handleTax, invoice, amount, taxRate));
            line.setRemark(in.remark());
            lines.add(line);
        }
        return lines;
    }

    private PurReturn requireAlive(Long bookId, Long id) {
        PurReturn header = returnMapper.selectOne(new LambdaQueryWrapper<PurReturn>()
                .eq(PurReturn::getBookId, bookId).eq(PurReturn::getId, id).isNull(PurReturn::getDeletedAt));
        if (header == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "进货退货单不存在");
        }
        return header;
    }

    private List<PurReturnLine> linesOf(Long bookId, Long docId) {
        return lineMapper.selectList(new LambdaQueryWrapper<PurReturnLine>()
                .eq(PurReturnLine::getBookId, bookId).eq(PurReturnLine::getDocId, docId).orderByAsc(PurReturnLine::getLineNo));
    }

    private void maskHeader(PurReturn header) {
        if (!TenantContextHolder.require().canViewPurchasePrice()) {
            header.setTotalAmount(null);
            header.setTotalCost(null);
        }
    }

    private void maskLines(PurReturn header, List<PurReturnLine> lines) {
        if (TenantContextHolder.require().canViewPurchasePrice()) {
            return;
        }
        header.setTotalAmount(null);
        header.setTotalCost(null);
        for (PurReturnLine line : lines) {
            line.setPrice(null);
            line.setAmount(null);
            line.setCostAmount(null);
        }
    }

    private DocDetail maskDetail(DocDetail detail) {
        maskLines(detail.header(), detail.lines());
        return detail;
    }

    private void assertDocTypeOpen(String internalDocType) {
        SystemConfigService cfg = systemConfigServiceProvider.getIfAvailable();
        if (cfg != null) {
            cfg.assertDocTypeOpen(internalDocType);
        }
    }
}
