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
import com.shengyitong.erp.finance.entity.FinArApBill;
import com.shengyitong.erp.finance.service.FinanceTradeService;
import com.shengyitong.erp.inventory.service.StockLedgerService;
import com.shengyitong.erp.master.entity.MstPartner;
import com.shengyitong.erp.master.entity.MstSku;
import com.shengyitong.erp.master.entity.MstWarehouse;
import com.shengyitong.erp.master.mapper.MstPartnerMapper;
import com.shengyitong.erp.master.mapper.MstSkuMapper;
import com.shengyitong.erp.master.mapper.MstWarehouseMapper;
import com.shengyitong.erp.platform.service.AuthService;
import com.shengyitong.erp.platform.service.DataScopeService;
import com.shengyitong.erp.platform.service.TenantAdminService;
import com.shengyitong.erp.purchase.PurchaseAmounts;
import com.shengyitong.erp.purchase.entity.PurOrder;
import com.shengyitong.erp.purchase.entity.PurOrderLine;
import com.shengyitong.erp.purchase.entity.PurReceipt;
import com.shengyitong.erp.purchase.entity.PurReceiptLine;
import com.shengyitong.erp.purchase.entity.PurReturn;
import com.shengyitong.erp.purchase.mapper.PurOrderLineMapper;
import com.shengyitong.erp.purchase.mapper.PurOrderMapper;
import com.shengyitong.erp.purchase.mapper.PurReceiptLineMapper;
import com.shengyitong.erp.purchase.mapper.PurReceiptMapper;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class PurchaseReceiptService implements DraftRestoreHandler, PendingAuditChecker {

    public record LineInput(Long sourceLineId, Long warehouseId, Long skuId, Long unitId,
                            BigDecimal qty, BigDecimal price, BigDecimal taxRate, String remark) {}

    public record SaveInput(String docNo, LocalDate bizDate, Long partnerId, Long warehouseId, Long handlerId,
                            Long sourceOrderId, String invoiceType, String remark, Integer version, List<LineInput> lines) {}

    public record DocDetail(PurReceipt header, List<PurReceiptLine> lines, boolean partialPermissionReadonly) {}

    private final PurReceiptMapper receiptMapper;
    private final PurReceiptLineMapper lineMapper;
    private final PurOrderMapper orderMapper;
    private final PurOrderLineMapper orderLineMapper;
    private final PurReturnMapper returnMapper;
    private final MstPartnerMapper partnerMapper;
    private final MstSkuMapper skuMapper;
    private final MstWarehouseMapper warehouseMapper;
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

    public PurchaseReceiptService(PurReceiptMapper receiptMapper, PurReceiptLineMapper lineMapper,
                                  PurOrderMapper orderMapper, PurOrderLineMapper orderLineMapper, PurReturnMapper returnMapper,
                                  MstPartnerMapper partnerMapper, MstSkuMapper skuMapper, MstWarehouseMapper warehouseMapper,
                                  StockLedgerService stockLedgerService, FinanceTradeService financeTradeService,
                                  AuthService authService, TenantAdminService tenantAdminService,
                                  RecycleBinService recycleBinService, IdempotencyService idempotencyService,
                                  AuditLogService auditLogService, CodeGeneratorService codeGeneratorService,
                                  ObjectProvider<SystemConfigService> systemConfigServiceProvider,
                                  DataScopeService dataScopeService, PurchaseAccess purchaseAccess) {
        this.receiptMapper = receiptMapper;
        this.lineMapper = lineMapper;
        this.orderMapper = orderMapper;
        this.orderLineMapper = orderLineMapper;
        this.returnMapper = returnMapper;
        this.partnerMapper = partnerMapper;
        this.skuMapper = skuMapper;
        this.warehouseMapper = warehouseMapper;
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
        return "PUR_RECEIPT".equals(docType);
    }

    @Override
    public long countPendingAudit(Long tenantId, Long bookId) {
        Long cnt = receiptMapper.selectCount(new LambdaQueryWrapper<PurReceipt>()
                .eq(PurReceipt::getBookId, bookId)
                .eq(PurReceipt::getStatus, "PENDING_AUDIT")
                .isNull(PurReceipt::getDeletedAt));
        return cnt == null ? 0L : cnt;
    }

    public PageResult<PurReceipt> page(long page, long size, String status) {
        TenantContext ctx = TenantContextHolder.require();
        LambdaQueryWrapper<PurReceipt> qw = new LambdaQueryWrapper<PurReceipt>()
                .eq(PurReceipt::getBookId, ctx.bookId())
                .isNull(PurReceipt::getDeletedAt)
                .orderByDesc(PurReceipt::getBizDate)
                .orderByDesc(PurReceipt::getId);
        if (status != null && !status.isBlank()) {
            qw.eq(PurReceipt::getStatus, status);
        }
        if (purchaseAccess.listUnrestricted()) {
            Page<PurReceipt> result = receiptMapper.selectPage(new Page<>(page, size), qw);
            result.getRecords().forEach(this::maskHeader);
            return new PageResult<>(result.getRecords(), result.getTotal(), page, size);
        }
        List<PurReceipt> visible = new ArrayList<>();
        for (PurReceipt header : receiptMapper.selectList(qw)) {
            List<PurReceiptLine> lines = linesOf(ctx.bookId(), header.getId());
            DataScopeService.DocAccess access = purchaseAccess.access(header.getCreatedBy(), warehouseIds(header, lines), header.getPartnerId());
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
        PurReceipt header = requireAlive(ctx.bookId(), id);
        List<PurReceiptLine> lines = linesOf(ctx.bookId(), id);
        DataScopeService.DocAccess access = purchaseAccess.access(header.getCreatedBy(), warehouseIds(header, lines), header.getPartnerId());
        if (access == DataScopeService.DocAccess.HIDDEN) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "进货单不存在");
        }
        boolean partial = access == DataScopeService.DocAccess.PARTIAL;
        if (partial) {
            lines = lines.stream().filter(line -> dataScopeService.warehouseAllowed(line.getWarehouseId())).toList();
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
        assertDocTypeOpen("PUR_RECEIPT");
        Prepared prepared = prepare(ctx, input);
        purchaseAccess.assertCanCreate(prepared.warehouseIds(), input.handlerId(), input.partnerId());
        authService.assertDateNotLocked(input.bizDate());
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        PurReceipt header = new PurReceipt();
        header.setTenantId(ctx.tenantId());
        header.setBookId(ctx.bookId());
        header.setDocNo(docNo(input.docNo(), input.bizDate()));
        copyHeader(header, input);
        header.setStatus("DRAFT");
        header.setCreatedBy(ctx.memberId());
        header.setCreatedAt(now);
        header.setUpdatedAt(now);
        header.setVersion(0);
        fillTotals(header, prepared.lines());
        receiptMapper.insert(header);
        for (PurReceiptLine line : prepared.lines()) {
            line.setDocId(header.getId());
            lineMapper.insert(line);
        }
        auditLogService.append("PURCHASE", "CREATE", "PUR_RECEIPT", header.getId(), header.getDocNo(), null, header);
        return maskDetail(new DocDetail(header, prepared.lines(), false));
    }

    @Transactional
    public DocDetail updateDraft(Long id, SaveInput input) {
        TenantContext ctx = TenantContextHolder.require();
        PurReceipt header = receiptMapper.selectForUpdate(ctx.tenantId(), ctx.bookId(), id);
        if (header == null || header.getDeletedAt() != null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "进货单不存在");
        }
        if (!"DRAFT".equals(header.getStatus())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "仅草稿可修改");
        }
        List<PurReceiptLine> old = linesOf(ctx.bookId(), id);
        purchaseAccess.assertMutable(header.getCreatedBy(), warehouseIds(header, old), header.getPartnerId());
        Prepared prepared = prepare(ctx, input);
        purchaseAccess.assertCanCreate(prepared.warehouseIds(), input.handlerId(), input.partnerId());
        authService.assertDateNotLocked(input.bizDate());
        if (input.version() != null && !input.version().equals(header.getVersion())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "单据已被他人修改，请刷新后重试");
        }
        copyHeader(header, input);
        header.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        fillTotals(header, prepared.lines());
        receiptMapper.updateById(header);
        lineMapper.delete(new LambdaQueryWrapper<PurReceiptLine>().eq(PurReceiptLine::getBookId, ctx.bookId()).eq(PurReceiptLine::getDocId, id));
        for (PurReceiptLine line : prepared.lines()) {
            line.setDocId(header.getId());
            lineMapper.insert(line);
        }
        auditLogService.append("PURCHASE", "UPDATE", "PUR_RECEIPT", header.getId(), header.getDocNo(), null, header);
        return maskDetail(new DocDetail(header, prepared.lines(), false));
    }

    @Transactional
    public DocDetail submit(Long id, String idemKey) {
        assertDocTypeOpen("PUR_RECEIPT");
        SystemConfigService cfg = systemConfigServiceProvider.getIfAvailable();
        if (cfg == null || !cfg.isAuditEnabled("PUR_RECEIPT")) {
            return post(id, idemKey);
        }
        TenantContext ctx = TenantContextHolder.require();
        PurReceipt header = receiptMapper.selectForUpdate(ctx.tenantId(), ctx.bookId(), id);
        if (header == null || header.getDeletedAt() != null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "进货单不存在");
        }
        if (!"DRAFT".equals(header.getStatus())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "仅草稿可提交审核");
        }
        purchaseAccess.assertMutable(header.getCreatedBy(), warehouseIds(header, linesOf(ctx.bookId(), id)), header.getPartnerId());
        authService.assertDateNotLocked(header.getBizDate());
        header.setStatus("PENDING_AUDIT");
        header.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        receiptMapper.updateById(header);
        auditLogService.append("PURCHASE", "SUBMIT", "PUR_RECEIPT", header.getId(), header.getDocNo(), null, header);
        return getDetail(id);
    }

    @Transactional
    public void deleteDraft(Long id) {
        TenantContext ctx = TenantContextHolder.require();
        PurReceipt header = receiptMapper.selectForUpdate(ctx.tenantId(), ctx.bookId(), id);
        if (header == null || header.getDeletedAt() != null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "进货单不存在");
        }
        if (!"DRAFT".equals(header.getStatus())) {
            throw new BizException(ErrorCode.ERR_POSTED_DOC_DELETE_FORBIDDEN);
        }
        purchaseAccess.assertMutable(header.getCreatedBy(), warehouseIds(header, linesOf(ctx.bookId(), id)), header.getPartnerId());
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        header.setDeletedAt(now);
        header.setUpdatedAt(now);
        receiptMapper.updateById(header);
        recycleBinService.recordDraftDeletion("PURCHASE", "PUR_RECEIPT", header.getId(), header.getDocNo(), header.getBizDate(), header.getTotalAmount());
        auditLogService.append("PURCHASE", "DELETE_TO_RECYCLE", "PUR_RECEIPT", header.getId(), header.getDocNo(), header, null);
    }

    @Transactional
    public DocDetail post(Long id, String idemKey) {
        return idempotencyService.execute(idemKey, "POST_PUR_RECEIPT_" + id, DocDetail.class, () -> doPost(id));
    }

    @Transactional
    public DocDetail unpost(Long id, String idemKey) {
        return idempotencyService.execute(idemKey, "UNPOST_PUR_RECEIPT_" + id, DocDetail.class, () -> doUnpost(id));
    }

    private DocDetail doPost(Long id) {
        TenantContext ctx = TenantContextHolder.require();
        assertDocTypeOpen("PUR_RECEIPT");
        assertBookEnabled();
        PurReceipt header = receiptMapper.selectForUpdate(ctx.tenantId(), ctx.bookId(), id);
        if (header == null || header.getDeletedAt() != null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "进货单不存在");
        }
        if (!"DRAFT".equals(header.getStatus()) && !"PENDING_AUDIT".equals(header.getStatus())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "当前单据状态不允许过账: " + header.getStatus());
        }
        List<PurReceiptLine> lines = linesOf(ctx.bookId(), id);
        if (lines.isEmpty()) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "明细行不能为空");
        }
        purchaseAccess.assertMutable(header.getCreatedBy(), warehouseIds(header, lines), header.getPartnerId());
        authService.assertDateNotLocked(header.getBizDate());
        SystemConfigService cfg = systemConfigServiceProvider.getIfAvailable();
        boolean allowOver = cfg != null && cfg.flag("allow_over_receipt", false);
        boolean requirePo = cfg != null && cfg.flag("pur_receipt_require_po", false);
        if (requirePo && header.getSourceOrderId() == null) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "进货单必须关联采购订单");
        }
        boolean directShip = header.getSourceOrderId() != null && consumeOrder(ctx, header, lines, allowOver);
        if (!directShip) {
            List<StockLedgerService.InboundMutation> inbound = new ArrayList<>();
            for (PurReceiptLine line : lines) {
                inbound.add(new StockLedgerService.InboundMutation(line.getId(), line.getWarehouseId(), line.getSkuId(),
                        line.getQty(), PurchaseAmounts.costUnitPrice(line.getCostAmount(), line.getQty()), line.getCostAmount()));
            }
            stockLedgerService.postInboundBatch(header.getBizDate(), "PUR_RECEIPT", header.getId(), header.getDocNo(), inbound);
        }
        FinArApBill bill = financeTradeService.openAp(header.getPartnerId(), "PUR_RECEIPT", header.getId(), header.getDocNo(),
                header.getBizDate(), header.getTotalAmount());
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        header.setApBillId(bill.getId());
        header.setStatus("POSTED");
        header.setPostedBy(ctx.memberId());
        header.setPostedAt(now);
        header.setUpdatedAt(now);
        receiptMapper.updateById(header);
        auditLogService.append("PURCHASE", "POST", "PUR_RECEIPT", header.getId(), header.getDocNo(), null, header);
        return maskDetail(new DocDetail(header, lines, false));
    }

    private boolean consumeOrder(TenantContext ctx, PurReceipt header, List<PurReceiptLine> lines, boolean allowOver) {
        PurOrder order = orderMapper.selectForUpdate(ctx.tenantId(), ctx.bookId(), header.getSourceOrderId());
        if (order == null || order.getDeletedAt() != null || !"POSTED".equals(order.getStatus())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "来源采购订单不存在或未生效");
        }
        if (!order.getPartnerId().equals(header.getPartnerId())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "进货供应商与采购订单不一致");
        }
        List<StockLedgerService.InboundMutation> transit = new ArrayList<>();
        boolean allFull = true;
        Set<Long> touched = new LinkedHashSet<>();
        for (PurReceiptLine line : lines) {
            if (line.getSourceLineId() == null) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, "关联订单的进货明细必须指定订单行");
            }
            PurOrderLine orderLine = orderLineMapper.selectForUpdate(line.getSourceLineId(), ctx.bookId());
            if (orderLine == null || !order.getId().equals(orderLine.getDocId())) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, "来源订单行不存在");
            }
            if (!orderLine.getSkuId().equals(line.getSkuId())) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, "进货商品与订单行不一致");
            }
            BigDecimal received = PurchaseAmounts.qty(orderLine.getReceivedQty());
            BigDecimal next = received.add(line.getQty());
            BigDecimal open = PurchaseAmounts.qty(orderLine.getQty()).subtract(received);
            if (next.compareTo(orderLine.getQty()) > 0 && !allowOver) {
                throw new BizException(ErrorCode.ERR_OVER_RECEIPT);
            }
            BigDecimal cut = line.getQty().min(open.max(BigDecimal.ZERO)).setScale(4, RoundingMode.HALF_UP);
            if (cut.compareTo(BigDecimal.ZERO) > 0 && !"DIRECT".equals(order.getBizType())) {
                transit.add(new StockLedgerService.InboundMutation(orderLine.getId(), order.getWarehouseId(), orderLine.getSkuId(),
                        cut.negate(), orderLine.getPrice(), orderLine.getAmount().negate()));
            }
            orderLine.setReceivedQty(next);
            orderLineMapper.updateById(orderLine);
            touched.add(orderLine.getId());
        }
        if (!transit.isEmpty()) {
            stockLedgerService.adjustInTransit(transit);
        }
        List<PurOrderLine> all = orderLineMapper.selectList(new LambdaQueryWrapper<PurOrderLine>()
                .eq(PurOrderLine::getBookId, ctx.bookId())
                .eq(PurOrderLine::getDocId, order.getId()));
        for (PurOrderLine line : all) {
            PurOrderLine fresh = touched.contains(line.getId()) ? orderLineMapper.selectById(line.getId()) : line;
            if (PurchaseAmounts.qty(fresh.getReceivedQty()).compareTo(fresh.getQty()) < 0) {
                allFull = false;
                break;
            }
        }
        if (allFull) {
            order.setStatus("CLOSED");
            order.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
            orderMapper.updateById(order);
        }
        return "DIRECT".equals(order.getBizType());
    }

    private DocDetail doUnpost(Long id) {
        TenantContext ctx = TenantContextHolder.require();
        PurReceipt header = receiptMapper.selectForUpdate(ctx.tenantId(), ctx.bookId(), id);
        if (header == null || header.getDeletedAt() != null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "进货单不存在");
        }
        if (!"POSTED".equals(header.getStatus())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "仅已过账进货单可反审核");
        }
        Long returns = returnMapper.selectCount(new LambdaQueryWrapper<PurReturn>()
                .eq(PurReturn::getBookId, ctx.bookId())
                .eq(PurReturn::getSourceReceiptId, id)
                .isNull(PurReturn::getDeletedAt)
                .in(PurReturn::getStatus, List.of("POSTED", "PENDING_AUDIT")));
        if (returns != null && returns > 0) {
            throw new BizException(ErrorCode.ERR_DOC_HAS_DOWNSTREAM);
        }
        if (header.getSourceOrderId() != null) {
            Long later = receiptMapper.selectCount(new LambdaQueryWrapper<PurReceipt>()
                    .eq(PurReceipt::getBookId, ctx.bookId())
                    .eq(PurReceipt::getSourceOrderId, header.getSourceOrderId())
                    .eq(PurReceipt::getStatus, "POSTED")
                    .isNull(PurReceipt::getDeletedAt)
                    .gt(PurReceipt::getPostedAt, header.getPostedAt()));
            if (later != null && later > 0) {
                throw new BizException(ErrorCode.ERR_DOC_HAS_DOWNSTREAM, "存在更晚的进货单，请先反审核下游单据");
            }
        }
        List<PurReceiptLine> lines = linesOf(ctx.bookId(), id);
        purchaseAccess.assertMutable(header.getCreatedBy(), warehouseIds(header, lines), header.getPartnerId());
        authService.assertDateNotLocked(header.getBizDate());
        if (header.getApBillId() != null) {
            financeTradeService.reverseOpenAp(header.getApBillId());
        }
        List<StockLedgerService.InboundMutation> inbound = new ArrayList<>();
        for (PurReceiptLine line : lines) {
            inbound.add(new StockLedgerService.InboundMutation(line.getId(), line.getWarehouseId(), line.getSkuId(),
                    line.getQty(), PurchaseAmounts.costUnitPrice(line.getCostAmount(), line.getQty()), line.getCostAmount()));
        }
        if (!sourceIsDirect(ctx, header)) {
            stockLedgerService.reverseInboundBatch(header.getBizDate(), "PUR_RECEIPT", header.getId(), header.getDocNo(), header.getPostedAt(), inbound);
        }
        restoreOrder(ctx, header, lines);
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        header.setStatus("DRAFT");
        header.setApBillId(null);
        header.setPostedBy(null);
        header.setPostedAt(null);
        header.setUpdatedAt(now);
        receiptMapper.updateById(header);
        auditLogService.append("PURCHASE", "UNPOST", "PUR_RECEIPT", header.getId(), header.getDocNo(), null, header);
        return maskDetail(new DocDetail(header, lines, false));
    }

    private boolean sourceIsDirect(TenantContext ctx, PurReceipt header) {
        if (header.getSourceOrderId() == null) {
            return false;
        }
        PurOrder order = orderMapper.selectById(header.getSourceOrderId());
        return order != null && ctx.bookId().equals(order.getBookId()) && "DIRECT".equals(order.getBizType());
    }

    private void restoreOrder(TenantContext ctx, PurReceipt header, List<PurReceiptLine> lines) {
        if (header.getSourceOrderId() == null) {
            return;
        }
        PurOrder order = orderMapper.selectForUpdate(ctx.tenantId(), ctx.bookId(), header.getSourceOrderId());
        if (order == null) {
            return;
        }
        List<StockLedgerService.InboundMutation> transit = new ArrayList<>();
        for (PurReceiptLine line : lines) {
            if (line.getSourceLineId() == null) {
                continue;
            }
            PurOrderLine orderLine = orderLineMapper.selectForUpdate(line.getSourceLineId(), ctx.bookId());
            if (orderLine == null) {
                continue;
            }
            BigDecimal receivedAfter = PurchaseAmounts.qty(orderLine.getReceivedQty());
            BigDecimal receivedBefore = receivedAfter.subtract(line.getQty());
            BigDecimal openBefore = PurchaseAmounts.qty(orderLine.getQty()).subtract(receivedBefore);
            BigDecimal restore = line.getQty().min(openBefore.max(BigDecimal.ZERO)).setScale(4, RoundingMode.HALF_UP);
            orderLine.setReceivedQty(receivedBefore.max(BigDecimal.ZERO.setScale(4)));
            orderLineMapper.updateById(orderLine);
            if (restore.compareTo(BigDecimal.ZERO) > 0 && !"DIRECT".equals(order.getBizType())) {
                transit.add(new StockLedgerService.InboundMutation(orderLine.getId(), order.getWarehouseId(), orderLine.getSkuId(),
                        restore, orderLine.getPrice(), orderLine.getAmount()));
            }
        }
        if (!transit.isEmpty()) {
            stockLedgerService.adjustInTransit(transit);
        }
        if ("CLOSED".equals(order.getStatus())) {
            order.setStatus("POSTED");
            order.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
            orderMapper.updateById(order);
        }
    }

    @Override
    public void restoreDraft(Long docId) {
        TenantContext ctx = TenantContextHolder.require();
        PurReceipt header = receiptMapper.selectOne(new LambdaQueryWrapper<PurReceipt>()
                .eq(PurReceipt::getBookId, ctx.bookId()).eq(PurReceipt::getId, docId));
        if (header == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "进货单不存在");
        }
        purchaseAccess.assertMutable(header.getCreatedBy(), warehouseIds(header, linesOf(ctx.bookId(), docId)), header.getPartnerId());
        header.setDeletedAt(null);
        header.setStatus("DRAFT");
        header.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        receiptMapper.updateById(header);
    }

    @Override
    public void purgeDraft(Long docId) {
        TenantContext ctx = TenantContextHolder.require();
        PurReceipt header = receiptMapper.selectOne(new LambdaQueryWrapper<PurReceipt>()
                .eq(PurReceipt::getBookId, ctx.bookId()).eq(PurReceipt::getId, docId));
        if (header == null) {
            return;
        }
        purchaseAccess.assertMutable(header.getCreatedBy(), warehouseIds(header, linesOf(ctx.bookId(), docId)), header.getPartnerId());
        lineMapper.delete(new LambdaQueryWrapper<PurReceiptLine>().eq(PurReceiptLine::getBookId, ctx.bookId()).eq(PurReceiptLine::getDocId, docId));
        receiptMapper.deleteById(docId);
    }

    private record Prepared(List<PurReceiptLine> lines, List<Long> warehouseIds) {}

    private Prepared prepare(TenantContext ctx, SaveInput input) {
        if (input.bizDate() == null || input.partnerId() == null || input.warehouseId() == null || input.lines() == null || input.lines().isEmpty()) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "日期、供应商、仓库和明细不能为空");
        }
        MstPartner partner = partnerMapper.selectById(input.partnerId());
        if (partner == null || (!"SUPPLIER".equals(partner.getPartnerRole()) && !"BOTH".equals(partner.getPartnerRole()))) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "采购单据只能选择供应商");
        }
        if (!"ENABLED".equals(partner.getStatus())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "供应商已停用");
        }
        SystemConfigService cfg = systemConfigServiceProvider.getIfAvailable();
        boolean handleTax = cfg == null || cfg.flag("handle_tax", true);
        boolean zeroControl = cfg == null || cfg.flag("zero_price_control", true);
        String invoice = input.invoiceType() == null || input.invoiceType().isBlank() ? "NONE" : input.invoiceType().trim().toUpperCase();
        if (!List.of("NONE", "VAT_NORMAL", "VAT_SPECIAL", "OTHER").contains(invoice)) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "票据类型不合法");
        }
        List<PurReceiptLine> lines = new ArrayList<>();
        Set<Long> warehouses = new LinkedHashSet<>();
        warehouses.add(input.warehouseId());
        dataScopeService.assertWarehouse(input.warehouseId());
        int no = 1;
        for (LineInput in : input.lines()) {
            if (in.skuId() == null || in.qty() == null || in.qty().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, "明细数量必须大于 0");
            }
            MstSku sku = skuMapper.selectById(in.skuId());
            if (sku == null || !"ENABLED".equals(sku.getStatus())) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, "商品不存在或已停用");
            }
            Long warehouseId = in.warehouseId() != null ? in.warehouseId() : input.warehouseId();
            MstWarehouse warehouse = warehouseMapper.selectById(warehouseId);
            if (warehouse == null || !"ENABLED".equals(warehouse.getStatus())) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, "仓库不存在或已停用");
            }
            dataScopeService.assertWarehouse(warehouseId);
            warehouses.add(warehouseId);
            BigDecimal price = PurchaseAmounts.price(in.price());
            if (zeroControl && price.compareTo(BigDecimal.ZERO) == 0) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, "采购单价不能为 0");
            }
            BigDecimal taxRate = in.taxRate() == null ? (sku.getTaxRate() == null ? BigDecimal.ZERO : sku.getTaxRate()) : in.taxRate();
            BigDecimal amount = PurchaseAmounts.taxInclusive(in.qty(), price);
            PurReceiptLine line = new PurReceiptLine();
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
            line.setReturnedQty(BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP));
            line.setRemark(in.remark());
            lines.add(line);
        }
        return new Prepared(lines, new ArrayList<>(warehouses));
    }

    private void copyHeader(PurReceipt header, SaveInput input) {
        String invoice = input.invoiceType() == null || input.invoiceType().isBlank() ? "NONE" : input.invoiceType().trim().toUpperCase();
        header.setBizDate(input.bizDate());
        header.setPartnerId(input.partnerId());
        header.setWarehouseId(input.warehouseId());
        header.setHandlerId(input.handlerId());
        header.setSourceOrderId(input.sourceOrderId());
        header.setInvoiceType(invoice);
        header.setRemark(input.remark());
    }

    private void fillTotals(PurReceipt header, List<PurReceiptLine> lines) {
        header.setTotalQty(lines.stream().map(PurReceiptLine::getQty).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(4, RoundingMode.HALF_UP));
        header.setTotalAmount(lines.stream().map(PurReceiptLine::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP));
        header.setTotalCost(lines.stream().map(PurReceiptLine::getCostAmount).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP));
    }

    private String docNo(String docNo, LocalDate bizDate) {
        return docNo != null && !docNo.isBlank() ? docNo.trim() : codeGeneratorService.nextCode("DOCUMENT", "PUR_RECEIPT", bizDate);
    }

    private PurReceipt requireAlive(Long bookId, Long id) {
        PurReceipt header = receiptMapper.selectOne(new LambdaQueryWrapper<PurReceipt>()
                .eq(PurReceipt::getBookId, bookId).eq(PurReceipt::getId, id).isNull(PurReceipt::getDeletedAt));
        if (header == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "进货单不存在");
        }
        return header;
    }

    private List<PurReceiptLine> linesOf(Long bookId, Long docId) {
        return lineMapper.selectList(new LambdaQueryWrapper<PurReceiptLine>()
                .eq(PurReceiptLine::getBookId, bookId).eq(PurReceiptLine::getDocId, docId).orderByAsc(PurReceiptLine::getLineNo));
    }

    private List<Long> warehouseIds(PurReceipt header, List<PurReceiptLine> lines) {
        Set<Long> ids = new LinkedHashSet<>();
        if (header.getWarehouseId() != null) {
            ids.add(header.getWarehouseId());
        }
        for (PurReceiptLine line : lines) {
            if (line.getWarehouseId() != null) {
                ids.add(line.getWarehouseId());
            }
        }
        return new ArrayList<>(ids);
    }

    private void maskHeader(PurReceipt header) {
        if (!TenantContextHolder.require().canViewPurchasePrice()) {
            header.setTotalAmount(null);
            header.setTotalCost(null);
        }
    }

    private void maskLines(PurReceipt header, List<PurReceiptLine> lines) {
        if (TenantContextHolder.require().canViewPurchasePrice()) {
            return;
        }
        header.setTotalAmount(null);
        header.setTotalCost(null);
        for (PurReceiptLine line : lines) {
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

    private void assertBookEnabled() {
        if (!"ENABLED".equals(tenantAdminService.getCurrentBook().getInitStatus())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "账套尚未正式启用，不能过账");
        }
    }
}
