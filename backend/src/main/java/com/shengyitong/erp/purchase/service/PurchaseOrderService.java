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
import com.shengyitong.erp.purchase.mapper.PurOrderLineMapper;
import com.shengyitong.erp.purchase.mapper.PurOrderMapper;
import com.shengyitong.erp.purchase.mapper.PurReceiptMapper;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class PurchaseOrderService implements DraftRestoreHandler, PendingAuditChecker {

    public record LineInput(Long skuId, Long unitId, BigDecimal qty, BigDecimal price, String remark) {}

    public record SaveInput(String docNo, LocalDate bizDate, Long partnerId, Long warehouseId, String bizType, Long handlerId,
                            LocalDate expectedDate, String receiveCustomer, Long receivePartnerId, String logisticsName,
                            Long logisticsId, String customerAddress, String remark, Integer version, List<LineInput> lines) {}

    public record DocDetail(PurOrder header, List<PurOrderLine> lines, boolean partialPermissionReadonly) {}

    public record OpenLine(Long orderId, String orderNo, LocalDate bizDate, Long partnerId, Long warehouseId,
                           Long lineId, Long skuId, Long unitId, BigDecimal qty, BigDecimal receivedQty,
                           BigDecimal openQty, BigDecimal price) {}

    private final PurOrderMapper orderMapper;
    private final PurOrderLineMapper lineMapper;
    private final PurReceiptMapper receiptMapper;
    private final MstPartnerMapper partnerMapper;
    private final MstSkuMapper skuMapper;
    private final MstWarehouseMapper warehouseMapper;
    private final StockLedgerService stockLedgerService;
    private final AuthService authService;
    private final TenantAdminService tenantAdminService;
    private final RecycleBinService recycleBinService;
    private final IdempotencyService idempotencyService;
    private final AuditLogService auditLogService;
    private final CodeGeneratorService codeGeneratorService;
    private final ObjectProvider<SystemConfigService> systemConfigServiceProvider;
    private final DataScopeService dataScopeService;
    private final PurchaseAccess purchaseAccess;

    public PurchaseOrderService(PurOrderMapper orderMapper, PurOrderLineMapper lineMapper, PurReceiptMapper receiptMapper,
                                MstPartnerMapper partnerMapper, MstSkuMapper skuMapper, MstWarehouseMapper warehouseMapper,
                                StockLedgerService stockLedgerService, AuthService authService,
                                TenantAdminService tenantAdminService, RecycleBinService recycleBinService,
                                IdempotencyService idempotencyService, AuditLogService auditLogService,
                                CodeGeneratorService codeGeneratorService, ObjectProvider<SystemConfigService> systemConfigServiceProvider,
                                DataScopeService dataScopeService, PurchaseAccess purchaseAccess) {
        this.orderMapper = orderMapper;
        this.lineMapper = lineMapper;
        this.receiptMapper = receiptMapper;
        this.partnerMapper = partnerMapper;
        this.skuMapper = skuMapper;
        this.warehouseMapper = warehouseMapper;
        this.stockLedgerService = stockLedgerService;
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
        return "PO".equals(docType);
    }

    @Override
    public long countPendingAudit(Long tenantId, Long bookId) {
        Long cnt = orderMapper.selectCount(new LambdaQueryWrapper<PurOrder>()
                .eq(PurOrder::getBookId, bookId)
                .eq(PurOrder::getStatus, "PENDING_AUDIT")
                .isNull(PurOrder::getDeletedAt));
        return cnt == null ? 0L : cnt;
    }

    public PageResult<PurOrder> page(long page, long size, String status) {
        TenantContext ctx = TenantContextHolder.require();
        LambdaQueryWrapper<PurOrder> qw = new LambdaQueryWrapper<PurOrder>()
                .eq(PurOrder::getBookId, ctx.bookId())
                .isNull(PurOrder::getDeletedAt)
                .orderByDesc(PurOrder::getBizDate)
                .orderByDesc(PurOrder::getId);
        if (status != null && !status.isBlank()) {
            qw.eq(PurOrder::getStatus, status);
        }
        if (purchaseAccess.listUnrestricted()) {
            Page<PurOrder> result = orderMapper.selectPage(new Page<>(page, size), qw);
            result.getRecords().forEach(this::maskHeader);
            return new PageResult<>(result.getRecords(), result.getTotal(), page, size);
        }
        List<PurOrder> visible = new ArrayList<>();
        for (PurOrder header : orderMapper.selectList(qw)) {
            DataScopeService.DocAccess access = purchaseAccess.access(header.getCreatedBy(), List.of(header.getWarehouseId()), header.getPartnerId());
            if (access == DataScopeService.DocAccess.HIDDEN) {
                continue;
            }
            if (access == DataScopeService.DocAccess.PARTIAL) {
                header.setTotalAmount(null);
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
        PurOrder header = requireAlive(ctx.bookId(), id);
        List<PurOrderLine> lines = linesOf(ctx.bookId(), id);
        DataScopeService.DocAccess access = purchaseAccess.access(header.getCreatedBy(), List.of(header.getWarehouseId()), header.getPartnerId());
        if (access == DataScopeService.DocAccess.HIDDEN) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "采购订单不存在");
        }
        boolean partial = access == DataScopeService.DocAccess.PARTIAL;
        if (partial || !ctx.canViewPurchasePrice()) {
            header.setTotalAmount(null);
            for (PurOrderLine line : lines) {
                line.setPrice(null);
                line.setAmount(null);
            }
        }
        if (partial) {
            header.setTotalQty(null);
        }
        return new DocDetail(header, lines, partial);
    }

    public List<OpenLine> openLines(Long partnerId) {
        TenantContext ctx = TenantContextHolder.require();
        List<PurOrder> orders = orderMapper.selectList(new LambdaQueryWrapper<PurOrder>()
                .eq(PurOrder::getBookId, ctx.bookId())
                .eq(PurOrder::getStatus, "POSTED")
                .isNull(PurOrder::getDeletedAt)
                .eq(partnerId != null, PurOrder::getPartnerId, partnerId)
                .orderByAsc(PurOrder::getBizDate));
        List<OpenLine> rows = new ArrayList<>();
        boolean showPrice = ctx.canViewPurchasePrice();
        for (PurOrder order : orders) {
            if (purchaseAccess.access(order.getCreatedBy(), List.of(order.getWarehouseId()), order.getPartnerId()) != DataScopeService.DocAccess.FULL) {
                continue;
            }
            for (PurOrderLine line : linesOf(ctx.bookId(), order.getId())) {
                BigDecimal open = PurchaseAmounts.qty(line.getQty()).subtract(PurchaseAmounts.qty(line.getReceivedQty()));
                if (open.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }
                rows.add(new OpenLine(order.getId(), order.getDocNo(), order.getBizDate(), order.getPartnerId(),
                        order.getWarehouseId(), line.getId(), line.getSkuId(), line.getUnitId(), line.getQty(),
                        line.getReceivedQty(), open, showPrice ? line.getPrice() : null));
            }
        }
        return rows;
    }

    public Map<String, String> reserveDocNo(LocalDate bizDate) {
        String mode = codeGeneratorService.codingMode("DOCUMENT", "PO");
        Map<String, String> result = new LinkedHashMap<>();
        result.put("codingMode", mode);
        result.put("docNo", "MANUAL".equalsIgnoreCase(mode) ? "" : codeGeneratorService.nextCode("DOCUMENT", "PO", bizDate));
        return result;
    }

    @Transactional
    public DocDetail createDraft(SaveInput input) {
        TenantContext ctx = TenantContextHolder.require();
        assertDocTypeOpen("PO");
        String bizType = normalizeBizType(input.bizType());
        validateMaster(input, bizType);
        assertCreateScope(input, bizType);
        authService.assertDateNotLocked(input.bizDate());
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        PurOrder header = new PurOrder();
        header.setTenantId(ctx.tenantId());
        header.setBookId(ctx.bookId());
        header.setDocNo(resolveDocNo(input.docNo(), input.bizDate()));
        header.setBizDate(input.bizDate());
        header.setPartnerId(input.partnerId());
        header.setBizType(bizType);
        header.setWarehouseId(direct(bizType) ? null : input.warehouseId());
        header.setHandlerId(input.handlerId());
        header.setExpectedDate(input.expectedDate());
        header.setReceiveCustomer(blankToNull(input.receiveCustomer()));
        header.setReceivePartnerId(input.receivePartnerId());
        header.setLogisticsName(blankToNull(input.logisticsName()));
        header.setLogisticsId(input.logisticsId());
        header.setCustomerAddress(blankToNull(input.customerAddress()));
        header.setStatus("DRAFT");
        header.setRemark(input.remark());
        header.setCreatedBy(ctx.memberId());
        header.setCreatedAt(now);
        header.setUpdatedAt(now);
        header.setVersion(0);
        List<PurOrderLine> lines = buildLines(ctx, input.lines(), direct(bizType));
        fillTotals(header, lines);
        orderMapper.insert(header);
        for (PurOrderLine line : lines) {
            line.setDocId(header.getId());
            lineMapper.insert(line);
        }
        auditLogService.append("PURCHASE", "CREATE", "PO", header.getId(), header.getDocNo(), null, header);
        return maskDetail(new DocDetail(header, lines, false));
    }

    @Transactional
    public DocDetail updateDraft(Long id, SaveInput input) {
        TenantContext ctx = TenantContextHolder.require();
        PurOrder header = orderMapper.selectForUpdate(ctx.tenantId(), ctx.bookId(), id);
        if (header == null || header.getDeletedAt() != null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "采购订单不存在");
        }
        if (!"DRAFT".equals(header.getStatus())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "仅草稿可修改");
        }
        purchaseAccess.assertMutable(header.getCreatedBy(), scopeWarehouses(header.getWarehouseId()), header.getPartnerId());
        String bizType = normalizeBizType(input.bizType());
        validateMaster(input, bizType);
        assertCreateScope(input, bizType);
        authService.assertDateNotLocked(input.bizDate());
        if (input.version() != null && !input.version().equals(header.getVersion())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "单据已被他人修改，请刷新后重试");
        }
        header.setBizDate(input.bizDate());
        header.setPartnerId(input.partnerId());
        header.setBizType(bizType);
        header.setWarehouseId(direct(bizType) ? null : input.warehouseId());
        header.setHandlerId(input.handlerId());
        header.setExpectedDate(input.expectedDate());
        header.setReceiveCustomer(blankToNull(input.receiveCustomer()));
        header.setReceivePartnerId(input.receivePartnerId());
        header.setLogisticsName(blankToNull(input.logisticsName()));
        header.setLogisticsId(input.logisticsId());
        header.setCustomerAddress(blankToNull(input.customerAddress()));
        header.setRemark(input.remark());
        header.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        List<PurOrderLine> lines = buildLines(ctx, input.lines(), direct(bizType));
        fillTotals(header, lines);
        orderMapper.updateById(header);
        lineMapper.delete(new LambdaQueryWrapper<PurOrderLine>().eq(PurOrderLine::getBookId, ctx.bookId()).eq(PurOrderLine::getDocId, id));
        for (PurOrderLine line : lines) {
            line.setDocId(header.getId());
            lineMapper.insert(line);
        }
        auditLogService.append("PURCHASE", "UPDATE", "PO", header.getId(), header.getDocNo(), null, header);
        return maskDetail(new DocDetail(header, lines, false));
    }

    @Transactional
    public DocDetail submit(Long id, String idemKey) {
        assertDocTypeOpen("PO");
        SystemConfigService cfg = systemConfigServiceProvider.getIfAvailable();
        if (cfg == null || !cfg.isAuditEnabled("PO")) {
            return post(id, idemKey);
        }
        TenantContext ctx = TenantContextHolder.require();
        PurOrder header = orderMapper.selectForUpdate(ctx.tenantId(), ctx.bookId(), id);
        if (header == null || header.getDeletedAt() != null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "采购订单不存在");
        }
        if (!"DRAFT".equals(header.getStatus())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "仅草稿可提交审核");
        }
        purchaseAccess.assertMutable(header.getCreatedBy(), List.of(header.getWarehouseId()), header.getPartnerId());
        authService.assertDateNotLocked(header.getBizDate());
        header.setStatus("PENDING_AUDIT");
        header.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        orderMapper.updateById(header);
        auditLogService.append("PURCHASE", "SUBMIT", "PO", header.getId(), header.getDocNo(), null, header);
        return getDetail(id);
    }

    @Transactional
    public void deleteDraft(Long id) {
        TenantContext ctx = TenantContextHolder.require();
        PurOrder header = orderMapper.selectForUpdate(ctx.tenantId(), ctx.bookId(), id);
        if (header == null || header.getDeletedAt() != null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "采购订单不存在");
        }
        if (!"DRAFT".equals(header.getStatus())) {
            throw new BizException(ErrorCode.ERR_POSTED_DOC_DELETE_FORBIDDEN);
        }
        purchaseAccess.assertMutable(header.getCreatedBy(), List.of(header.getWarehouseId()), header.getPartnerId());
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        header.setDeletedAt(now);
        header.setUpdatedAt(now);
        orderMapper.updateById(header);
        recycleBinService.recordDraftDeletion("PURCHASE", "PO", header.getId(), header.getDocNo(), header.getBizDate(), header.getTotalAmount());
        auditLogService.append("PURCHASE", "DELETE_TO_RECYCLE", "PO", header.getId(), header.getDocNo(), header, null);
    }

    @Transactional
    public DocDetail post(Long id, String idemKey) {
        return idempotencyService.execute(idemKey, "POST_PO_" + id, DocDetail.class, () -> doPost(id));
    }

    @Transactional
    public DocDetail unpost(Long id, String idemKey) {
        return idempotencyService.execute(idemKey, "UNPOST_PO_" + id, DocDetail.class, () -> doUnpost(id));
    }

    private DocDetail doPost(Long id) {
        TenantContext ctx = TenantContextHolder.require();
        assertDocTypeOpen("PO");
        assertBookEnabled();
        PurOrder header = orderMapper.selectForUpdate(ctx.tenantId(), ctx.bookId(), id);
        if (header == null || header.getDeletedAt() != null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "采购订单不存在");
        }
        if (!"DRAFT".equals(header.getStatus()) && !"PENDING_AUDIT".equals(header.getStatus())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "当前单据状态不允许过账: " + header.getStatus());
        }
        List<PurOrderLine> lines = linesOf(ctx.bookId(), id);
        if (lines.isEmpty()) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "明细行不能为空");
        }
        purchaseAccess.assertMutable(header.getCreatedBy(), scopeWarehouses(header.getWarehouseId()), header.getPartnerId());
        authService.assertDateNotLocked(header.getBizDate());
        if (!direct(header.getBizType())) {
            List<StockLedgerService.InboundMutation> transit = new ArrayList<>();
            for (PurOrderLine line : lines) {
                transit.add(new StockLedgerService.InboundMutation(line.getId(), header.getWarehouseId(), line.getSkuId(),
                        line.getQty(), line.getPrice(), line.getAmount()));
            }
            stockLedgerService.adjustInTransit(transit);
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        header.setStatus("POSTED");
        header.setPostedBy(ctx.memberId());
        header.setPostedAt(now);
        header.setUpdatedAt(now);
        orderMapper.updateById(header);
        auditLogService.append("PURCHASE", "POST", "PO", header.getId(), header.getDocNo(), null, header);
        return maskDetail(new DocDetail(header, lines, false));
    }

    private DocDetail doUnpost(Long id) {
        TenantContext ctx = TenantContextHolder.require();
        PurOrder header = orderMapper.selectForUpdate(ctx.tenantId(), ctx.bookId(), id);
        if (header == null || header.getDeletedAt() != null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "采购订单不存在");
        }
        if (!"POSTED".equals(header.getStatus()) && !"CLOSED".equals(header.getStatus())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "仅已过账或已关闭的订单可反审核");
        }
        Long downstream = receiptMapper.selectCount(new LambdaQueryWrapper<PurReceipt>()
                .eq(PurReceipt::getBookId, ctx.bookId())
                .eq(PurReceipt::getSourceOrderId, id)
                .isNull(PurReceipt::getDeletedAt));
        if (downstream != null && downstream > 0) {
            throw new BizException(ErrorCode.ERR_DOC_HAS_DOWNSTREAM);
        }
        List<PurOrderLine> lines = linesOf(ctx.bookId(), id);
        purchaseAccess.assertMutable(header.getCreatedBy(), scopeWarehouses(header.getWarehouseId()), header.getPartnerId());
        authService.assertDateNotLocked(header.getBizDate());
        if (!direct(header.getBizType())) {
            List<StockLedgerService.InboundMutation> transit = new ArrayList<>();
            for (PurOrderLine line : lines) {
                BigDecimal open = PurchaseAmounts.qty(line.getQty()).subtract(PurchaseAmounts.qty(line.getReceivedQty()));
                if (open.compareTo(BigDecimal.ZERO) > 0) {
                    transit.add(new StockLedgerService.InboundMutation(line.getId(), header.getWarehouseId(), line.getSkuId(),
                            open.negate(), line.getPrice(), line.getAmount().negate()));
                }
            }
            if (!transit.isEmpty()) {
                stockLedgerService.adjustInTransit(transit);
            }
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        header.setStatus("DRAFT");
        header.setPostedBy(null);
        header.setPostedAt(null);
        header.setUpdatedAt(now);
        orderMapper.updateById(header);
        auditLogService.append("PURCHASE", "UNPOST", "PO", header.getId(), header.getDocNo(), null, header);
        return maskDetail(new DocDetail(header, lines, false));
    }

    @Override
    public void restoreDraft(Long docId) {
        TenantContext ctx = TenantContextHolder.require();
        PurOrder header = orderMapper.selectOne(new LambdaQueryWrapper<PurOrder>()
                .eq(PurOrder::getBookId, ctx.bookId())
                .eq(PurOrder::getId, docId));
        if (header == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "采购订单不存在");
        }
        purchaseAccess.assertMutable(header.getCreatedBy(), scopeWarehouses(header.getWarehouseId()), header.getPartnerId());
        header.setDeletedAt(null);
        header.setStatus("DRAFT");
        header.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        orderMapper.updateById(header);
    }

    @Override
    public void purgeDraft(Long docId) {
        TenantContext ctx = TenantContextHolder.require();
        PurOrder header = orderMapper.selectOne(new LambdaQueryWrapper<PurOrder>()
                .eq(PurOrder::getBookId, ctx.bookId())
                .eq(PurOrder::getId, docId));
        if (header == null) {
            return;
        }
        purchaseAccess.assertMutable(header.getCreatedBy(), scopeWarehouses(header.getWarehouseId()), header.getPartnerId());
        lineMapper.delete(new LambdaQueryWrapper<PurOrderLine>().eq(PurOrderLine::getBookId, ctx.bookId()).eq(PurOrderLine::getDocId, docId));
        orderMapper.deleteById(docId);
    }

    private void validateMaster(SaveInput input, String bizType) {
        if (input.bizDate() == null || input.partnerId() == null || input.lines() == null || input.lines().isEmpty()) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "日期、供应商和明细不能为空");
        }
        if (!direct(bizType) && input.warehouseId() == null) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "普通采购必须选择仓库");
        }
        MstPartner partner = partnerMapper.selectById(input.partnerId());
        if (partner == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "供应商不存在");
        }
        String role = partner.getPartnerRole() == null ? "" : partner.getPartnerRole();
        if (!"SUPPLIER".equals(role) && !"BOTH".equals(role)) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "采购单据只能选择供应商");
        }
        if (!"ENABLED".equals(partner.getStatus())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "供应商已停用");
        }
        if (!direct(bizType)) {
            MstWarehouse warehouse = warehouseMapper.selectById(input.warehouseId());
            if (warehouse == null || !"ENABLED".equals(warehouse.getStatus())) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, "仓库不存在或已停用");
            }
            dataScopeService.assertWarehouse(input.warehouseId());
        }
    }

    private List<PurOrderLine> buildLines(TenantContext ctx, List<LineInput> inputs, boolean directShip) {
        SystemConfigService cfg = systemConfigServiceProvider.getIfAvailable();
        boolean zeroControl = cfg == null || cfg.flag("zero_price_control", true);
        List<PurOrderLine> lines = new ArrayList<>();
        int no = 1;
        for (LineInput in : inputs) {
            if (in.skuId() == null || in.qty() == null || in.qty().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, "明细数量必须大于 0");
            }
            MstSku sku = skuMapper.selectById(in.skuId());
            if (sku == null || !"ENABLED".equals(sku.getStatus())) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, "商品不存在或已停用");
            }
            if (directShip && !"SERVICE".equals(sku.getSkuType())) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, "直运采购只能选择劳务商品");
            }
            BigDecimal price = PurchaseAmounts.price(in.price());
            if (zeroControl && price.compareTo(BigDecimal.ZERO) == 0) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, "采购单价不能为 0");
            }
            PurOrderLine line = new PurOrderLine();
            line.setTenantId(ctx.tenantId());
            line.setBookId(ctx.bookId());
            line.setLineNo(no++);
            line.setSkuId(in.skuId());
            line.setUnitId(in.unitId() != null ? in.unitId() : sku.getBaseUnitId());
            line.setQty(PurchaseAmounts.qty(in.qty()));
            line.setPrice(price);
            line.setAmount(PurchaseAmounts.taxInclusive(in.qty(), price));
            line.setReceivedQty(BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP));
            line.setRemark(in.remark());
            lines.add(line);
        }
        return lines;
    }

    private void fillTotals(PurOrder header, List<PurOrderLine> lines) {
        header.setTotalQty(lines.stream().map(PurOrderLine::getQty).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(4, RoundingMode.HALF_UP));
        header.setTotalAmount(lines.stream().map(PurOrderLine::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP));
    }

    private String resolveDocNo(String docNo, LocalDate bizDate) {
        if (docNo != null && !docNo.isBlank()) {
            return docNo.trim();
        }
        return codeGeneratorService.nextCode("DOCUMENT", "PO", bizDate);
    }

    private PurOrder requireAlive(Long bookId, Long id) {
        PurOrder header = orderMapper.selectOne(new LambdaQueryWrapper<PurOrder>()
                .eq(PurOrder::getBookId, bookId)
                .eq(PurOrder::getId, id)
                .isNull(PurOrder::getDeletedAt));
        if (header == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "采购订单不存在");
        }
        return header;
    }

    private List<PurOrderLine> linesOf(Long bookId, Long docId) {
        return lineMapper.selectList(new LambdaQueryWrapper<PurOrderLine>()
                .eq(PurOrderLine::getBookId, bookId)
                .eq(PurOrderLine::getDocId, docId)
                .orderByAsc(PurOrderLine::getLineNo));
    }

    private void maskHeader(PurOrder header) {
        if (!TenantContextHolder.require().canViewPurchasePrice()) {
            header.setTotalAmount(null);
        }
    }

    private DocDetail maskDetail(DocDetail detail) {
        if (TenantContextHolder.require().canViewPurchasePrice()) {
            return detail;
        }
        detail.header().setTotalAmount(null);
        for (PurOrderLine line : detail.lines()) {
            line.setPrice(null);
            line.setAmount(null);
        }
        return detail;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private void assertCreateScope(SaveInput input, String bizType) {
        if (direct(bizType)) {
            purchaseAccess.assertCanCreateWithoutWarehouse(input.partnerId(), input.handlerId());
            return;
        }
        purchaseAccess.assertCanCreate(List.of(input.warehouseId()), input.handlerId(), input.partnerId());
    }

    private String normalizeBizType(String raw) {
        if (raw == null || raw.isBlank() || "NORMAL".equalsIgnoreCase(raw)) {
            return "NORMAL";
        }
        if ("DIRECT".equalsIgnoreCase(raw)) {
            SystemConfigService cfg = systemConfigServiceProvider.getIfAvailable();
            if (cfg == null || !cfg.flag("direct_shipment_enabled", false)) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, "未启用直运业务，不能选择直运采购");
            }
            return "DIRECT";
        }
        throw new BizException(ErrorCode.ERR_BAD_REQUEST, "业务类型只能是普通采购或直运采购");
    }

    private static boolean direct(String bizType) {
        return "DIRECT".equals(bizType);
    }

    private static List<Long> scopeWarehouses(Long warehouseId) {
        return warehouseId == null ? List.of() : List.of(warehouseId);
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
