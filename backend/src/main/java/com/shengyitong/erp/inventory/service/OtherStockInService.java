package com.shengyitong.erp.inventory.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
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
import com.shengyitong.erp.inventory.entity.InvOtherIn;
import com.shengyitong.erp.inventory.entity.InvOtherInLine;
import com.shengyitong.erp.inventory.mapper.InvOtherInLineMapper;
import com.shengyitong.erp.inventory.mapper.InvOtherInMapper;
import com.shengyitong.erp.platform.service.AuthService;
import com.shengyitong.erp.platform.service.DataScopeService;
import com.shengyitong.erp.system.service.CodeGeneratorService;
import com.shengyitong.erp.system.service.PendingAuditChecker;
import com.shengyitong.erp.system.service.SystemConfigService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class OtherStockInService implements DraftRestoreHandler, PendingAuditChecker {

    public record LineInput(Long warehouseId, Long skuId, Long unitId, BigDecimal qty, BigDecimal unitCost, String remark, String extJson) {
        public LineInput(Long warehouseId, Long skuId, Long unitId, BigDecimal qty, BigDecimal unitCost, String remark) {
            this(warehouseId, skuId, unitId, qty, unitCost, remark, null);
        }
    }
    public record CreateInput(String docNo, LocalDate bizDate, Long warehouseId, String reasonEnumCode,
                              Long handlerId, String remark, Integer version, List<LineInput> lines,
                              Integer templateVersion, String extJson) {
        public CreateInput(String docNo, LocalDate bizDate, Long warehouseId, String reasonEnumCode,
                           Long handlerId, String remark, Integer version, List<LineInput> lines) {
            this(docNo, bizDate, warehouseId, reasonEnumCode, handlerId, remark, version, lines, 1, null);
        }
    }
    public record DocDetail(InvOtherIn header, List<InvOtherInLine> lines, boolean partialPermissionReadonly) {}

    private final InvOtherInMapper headerMapper;
    private final InvOtherInLineMapper lineMapper;
    private final StockLedgerService stockLedgerService;
    private final AuthService authService;
    private final RecycleBinService recycleBinService;
    private final IdempotencyService idempotencyService;
    private final AuditLogService auditLogService;
    private final CodeGeneratorService codeGeneratorService;
    private final ObjectProvider<SystemConfigService> systemConfigServiceProvider;
    private final ObjectMapper objectMapper;
    private final DataScopeService dataScopeService;

    public OtherStockInService(InvOtherInMapper headerMapper,
                               InvOtherInLineMapper lineMapper,
                               StockLedgerService stockLedgerService,
                               AuthService authService,
                               RecycleBinService recycleBinService,
                               IdempotencyService idempotencyService,
                               AuditLogService auditLogService,
                               CodeGeneratorService codeGeneratorService,
                               ObjectProvider<SystemConfigService> systemConfigServiceProvider,
                               ObjectMapper objectMapper,
                               DataScopeService dataScopeService) {
        this.headerMapper = headerMapper;
        this.lineMapper = lineMapper;
        this.stockLedgerService = stockLedgerService;
        this.authService = authService;
        this.recycleBinService = recycleBinService;
        this.idempotencyService = idempotencyService;
        this.auditLogService = auditLogService;
        this.codeGeneratorService = codeGeneratorService;
        this.systemConfigServiceProvider = systemConfigServiceProvider;
        this.objectMapper = objectMapper;
        this.dataScopeService = dataScopeService;
    }

    @Override
    public boolean supports(String docType) {
        return "INV_OTHER_IN".equals(docType) || "OTHER_STOCK_IN".equals(docType);
    }

    @Override
    public long countPendingAudit(Long tenantId, Long bookId) {
        Long cnt = headerMapper.selectCount(new LambdaQueryWrapper<InvOtherIn>()
                .eq(InvOtherIn::getBookId, bookId)
                .eq(InvOtherIn::getStatus, "PENDING_AUDIT")
                .isNull(InvOtherIn::getDeletedAt));
        return cnt == null ? 0L : cnt;
    }

    @Override
    public void restoreDraft(Long docId) {
        TenantContext ctx = TenantContextHolder.require();
        InvOtherIn header = headerMapper.selectOne(new LambdaQueryWrapper<InvOtherIn>()
                .eq(InvOtherIn::getBookId, ctx.bookId())
                .eq(InvOtherIn::getId, docId));
        if (header == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "其他入库单不存在");
        }
        assertMutable(header, linesOf(ctx.bookId(), docId));
        headerMapper.update(null, new LambdaUpdateWrapper<InvOtherIn>()
                .eq(InvOtherIn::getBookId, ctx.bookId())
                .eq(InvOtherIn::getId, docId)
                .set(InvOtherIn::getDeletedAt, null)
                .set(InvOtherIn::getStatus, "DRAFT")
                .set(InvOtherIn::getUpdatedAt, LocalDateTime.now(ZoneOffset.UTC)));
    }

    @Override
    public void purgeDraft(Long docId) {
        TenantContext ctx = TenantContextHolder.require();
        InvOtherIn header = headerMapper.selectOne(new LambdaQueryWrapper<InvOtherIn>()
                .eq(InvOtherIn::getBookId, ctx.bookId())
                .eq(InvOtherIn::getId, docId));
        if (header == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "其他入库单不存在");
        }
        assertMutable(header, linesOf(ctx.bookId(), docId));
        lineMapper.delete(new LambdaQueryWrapper<InvOtherInLine>()
                .eq(InvOtherInLine::getBookId, ctx.bookId())
                .eq(InvOtherInLine::getDocId, docId));
        headerMapper.delete(new LambdaQueryWrapper<InvOtherIn>()
                .eq(InvOtherIn::getBookId, ctx.bookId())
                .eq(InvOtherIn::getId, docId)
                .eq(InvOtherIn::getStatus, "DRAFT"));
    }

    public PageResult<InvOtherIn> page(long page, long size, String status) {
        TenantContext ctx = TenantContextHolder.require();
        LambdaQueryWrapper<InvOtherIn> qw = new LambdaQueryWrapper<InvOtherIn>()
                .eq(InvOtherIn::getBookId, ctx.bookId())
                .isNull(InvOtherIn::getDeletedAt);
        if (status != null && !status.isBlank()) {
            qw.eq(InvOtherIn::getStatus, status);
        }
        qw.orderByDesc(InvOtherIn::getId);
        if (dataScopeService.documentsOpen()) {
            Page<InvOtherIn> p = headerMapper.selectPage(new Page<>(page, size), qw);
            if (!ctx.canViewInventoryCost()) {
                for (InvOtherIn header : p.getRecords()) {
                    header.setTotalAmount(null);
                }
            }
            return new PageResult<>(p.getRecords(), p.getTotal(), page, size);
        }
        List<InvOtherIn> all = headerMapper.selectList(qw);
        List<InvOtherIn> visible = new ArrayList<>();
        if (!all.isEmpty()) {
            List<Long> docIds = all.stream().map(InvOtherIn::getId).toList();
            Map<Long, List<InvOtherInLine>> linesByDoc = lineMapper.selectList(new LambdaQueryWrapper<InvOtherInLine>()
                            .eq(InvOtherInLine::getBookId, ctx.bookId())
                            .in(InvOtherInLine::getDocId, docIds))
                    .stream()
                    .collect(java.util.stream.Collectors.groupingBy(InvOtherInLine::getDocId));
            for (InvOtherIn header : all) {
                List<InvOtherInLine> lines = linesByDoc.getOrDefault(header.getId(), List.of());
                DataScopeService.DocAccess access = dataScopeService.assessDocument(header.getCreatedBy(), warehouseIdsOf(header, lines));
                if (access == DataScopeService.DocAccess.HIDDEN) {
                    continue;
                }
                if (access == DataScopeService.DocAccess.PARTIAL || !ctx.canViewInventoryCost()) {
                    header.setTotalAmount(null);
                    if (access == DataScopeService.DocAccess.PARTIAL) {
                        header.setTotalQty(null);
                    }
                }
                visible.add(header);
            }
        }
        int from = (int) Math.min(Math.max(0, (page - 1) * size), visible.size());
        int to = (int) Math.min(from + size, visible.size());
        return new PageResult<>(visible.subList(from, to), visible.size(), page, size);
    }

    public DocDetail getDetail(Long id) {
        TenantContext ctx = TenantContextHolder.require();
        InvOtherIn header = headerMapper.selectOne(new LambdaQueryWrapper<InvOtherIn>()
                .eq(InvOtherIn::getBookId, ctx.bookId())
                .eq(InvOtherIn::getId, id)
                .isNull(InvOtherIn::getDeletedAt));
        if (header == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "其他入库单不存在");
        }
        List<InvOtherInLine> lines = linesOf(ctx.bookId(), id);
        DataScopeService.DocAccess access = dataScopeService.assessDocument(header.getCreatedBy(), warehouseIdsOf(header, lines));
        if (access == DataScopeService.DocAccess.HIDDEN) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "其他入库单不存在");
        }
        boolean partial = access == DataScopeService.DocAccess.PARTIAL;
        if (partial) {
            lines = lines.stream()
                    .filter(line -> dataScopeService.warehouseAllowed(line.getWarehouseId() != null ? line.getWarehouseId() : header.getWarehouseId()))
                    .toList();
            header.setTotalAmount(null);
            header.setTotalQty(null);
            if (!dataScopeService.warehouseAllowed(header.getWarehouseId())) {
                header.setWarehouseId(null);
            }
        }
        maskCosts(header, lines);
        return new DocDetail(header, lines, partial);
    }

    @Transactional
    public DocDetail createDraft(CreateInput input) {
        TenantContext ctx = TenantContextHolder.require();
        assertDocTypeOpen("INV_OTHER_IN");
        authService.assertDateNotLocked(input.bizDate());
        validateLines(input.lines());
        List<Long> warehouseIds = new ArrayList<>();
        if (input.warehouseId() != null) {
            warehouseIds.add(input.warehouseId());
        }
        for (LineInput line : input.lines()) {
            warehouseIds.add(line.warehouseId() != null ? line.warehouseId() : input.warehouseId());
        }
        dataScopeService.assertCanCreateDocument(warehouseIds, input.handlerId());

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        InvOtherIn header = new InvOtherIn();
        header.setTenantId(ctx.tenantId());
        header.setBookId(ctx.bookId());
        header.setDocNo(input.docNo() != null && !input.docNo().isBlank()
                ? input.docNo().trim()
                : codeGeneratorService.nextCode("DOCUMENT", "INV_OTHER_IN", input.bizDate()));
        header.setBizDate(input.bizDate());
        header.setWarehouseId(input.warehouseId());
        header.setReasonEnumCode(input.reasonEnumCode());
        header.setHandlerId(input.handlerId());
        header.setStatus("DRAFT");
        header.setTemplateVersion(input.templateVersion() != null ? input.templateVersion() : 1);
        header.setRemark(input.remark());
        header.setExtJson(input.extJson());
        header.setCreatedBy(ctx.memberId());
        header.setCreatedAt(now);
        header.setUpdatedAt(now);
        header.setVersion(0);

        List<InvOtherInLine> builtLines = buildLines(ctx, header, input.lines());
        header.setTotalQty(builtLines.stream().map(InvOtherInLine::getQty).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(4, RoundingMode.HALF_UP));
        header.setTotalAmount(builtLines.stream().map(InvOtherInLine::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP));
        headerMapper.insert(header);

        for (InvOtherInLine line : builtLines) {
            line.setDocId(header.getId());
            lineMapper.insert(line);
        }

        auditLogService.append("INVENTORY", "CREATE", "INV_OTHER_IN", header.getId(), header.getDocNo(), null, header);
        maskCosts(header, builtLines);
        return new DocDetail(header, builtLines, false);
    }

    @Transactional
    public DocDetail submit(Long id, String idemKey) {
        assertDocTypeOpen("INV_OTHER_IN");
        SystemConfigService cfg = systemConfigServiceProvider.getIfAvailable();
        boolean auditEnabled = cfg != null && cfg.isAuditEnabled("INV_OTHER_IN");
        if (!auditEnabled) {
            return post(id, idemKey);
        }
        TenantContext ctx = TenantContextHolder.require();
        InvOtherIn header = headerMapper.selectForUpdate(ctx.tenantId(), ctx.bookId(), id);
        if (header == null || header.getDeletedAt() != null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "其他入库单不存在");
        }
        if (!"DRAFT".equals(header.getStatus())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "仅草稿状态可提交审核");
        }
        assertMutable(header, linesOf(ctx.bookId(), id));
        authService.assertDateNotLocked(header.getBizDate());
        header.setStatus("PENDING_AUDIT");
        header.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        headerMapper.updateById(header);
        auditLogService.append("INVENTORY", "SUBMIT", "INV_OTHER_IN", header.getId(), header.getDocNo(), null, header);
        return getDetail(id);
    }

    @Transactional
    public void deleteDraftToRecycleBin(Long id) {
        TenantContext ctx = TenantContextHolder.require();
        InvOtherIn header = headerMapper.selectForUpdate(ctx.tenantId(), ctx.bookId(), id);
        if (header == null || header.getDeletedAt() != null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "其他入库单不存在");
        }
        if (!"DRAFT".equals(header.getStatus())) {
            throw new BizException(ErrorCode.ERR_POSTED_DOC_DELETE_FORBIDDEN);
        }
        assertMutable(header, linesOf(ctx.bookId(), id));
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        header.setDeletedAt(now);
        header.setUpdatedAt(now);
        headerMapper.updateById(header);

        recycleBinService.recordDraftDeletion("INVENTORY", "INV_OTHER_IN",
                header.getId(), header.getDocNo(), header.getBizDate(), header.getTotalAmount());
        auditLogService.append("INVENTORY", "DELETE_TO_RECYCLE", "INV_OTHER_IN", header.getId(), header.getDocNo(), header, null);
    }

    @Transactional
    public DocDetail post(Long id, String idemKey) {
        return idempotencyService.execute(idemKey, "POST_OTHER_STOCK_IN_" + id, DocDetail.class, () -> doPost(id));
    }

    @Transactional
    public DocDetail unpost(Long id, String idemKey) {
        return idempotencyService.execute(idemKey, "UNPOST_OTHER_STOCK_IN_" + id, DocDetail.class, () -> doUnpost(id));
    }

    private DocDetail doPost(Long id) {
        TenantContext ctx = TenantContextHolder.require();
        assertDocTypeOpen("INV_OTHER_IN");
        InvOtherIn header = headerMapper.selectForUpdate(ctx.tenantId(), ctx.bookId(), id);
        if (header == null || header.getDeletedAt() != null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "其他入库单不存在");
        }
        if (!"DRAFT".equals(header.getStatus()) && !"PENDING_AUDIT".equals(header.getStatus())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "当前单据状态不允许过账: " + header.getStatus());
        }
        authService.assertDateNotLocked(header.getBizDate());

        List<InvOtherInLine> lines = lineMapper.selectList(new LambdaQueryWrapper<InvOtherInLine>()
                .eq(InvOtherInLine::getBookId, ctx.bookId())
                .eq(InvOtherInLine::getDocId, id)
                .orderByAsc(InvOtherInLine::getLineNo));
        if (lines.isEmpty()) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "明细行不能为空");
        }
        assertMutable(header, lines);

        List<StockLedgerService.InboundMutation> mutations = lines.stream()
                .map(l -> new StockLedgerService.InboundMutation(
                        l.getId(), l.getWarehouseId(), l.getSkuId(), l.getQty(), l.getUnitCost(), l.getAmount()))
                .toList();
        stockLedgerService.postInboundBatch(header.getBizDate(), "INV_OTHER_IN", header.getId(), header.getDocNo(), mutations);

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        header.setStatus("POSTED");
        header.setPostedBy(ctx.memberId());
        header.setPostedAt(now);
        header.setUpdatedAt(now);
        headerMapper.updateById(header);

        auditLogService.append("INVENTORY", "POST", "INV_OTHER_IN", header.getId(), header.getDocNo(), null, header);
        maskCosts(header, lines);
        return new DocDetail(header, lines, false);
    }

    private DocDetail doUnpost(Long id) {
        TenantContext ctx = TenantContextHolder.require();
        InvOtherIn header = headerMapper.selectForUpdate(ctx.tenantId(), ctx.bookId(), id);
        if (header == null || header.getDeletedAt() != null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "其他入库单不存在");
        }
        if (!"POSTED".equals(header.getStatus())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "仅已生效单据允许反审核");
        }
        authService.assertDateNotLocked(header.getBizDate());

        List<InvOtherInLine> lines = linesOf(ctx.bookId(), id);
        assertMutable(header, lines);
        List<StockLedgerService.InboundMutation> mutations = lines.stream()
                .map(l -> new StockLedgerService.InboundMutation(
                        l.getId(), l.getWarehouseId(), l.getSkuId(), l.getQty(), l.getUnitCost(), l.getAmount()))
                .toList();

        stockLedgerService.reverseInboundBatch(header.getBizDate(), "INV_OTHER_IN",
                header.getId(), header.getDocNo(), header.getPostedAt(), mutations);

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        header.setStatus("DRAFT");
        header.setPostedBy(null);
        header.setPostedAt(null);
        header.setUpdatedAt(now);
        headerMapper.updateById(header);

        auditLogService.append("INVENTORY", "UNPOST", "INV_OTHER_IN", header.getId(), header.getDocNo(), null, header);
        maskCosts(header, lines);
        return new DocDetail(header, lines, false);
    }

    private void assertMutable(InvOtherIn header, List<InvOtherInLine> lines) {
        dataScopeService.assertDocumentMutable(header.getCreatedBy(), warehouseIdsOf(header, lines));
    }

    private List<InvOtherInLine> linesOf(Long bookId, Long docId) {
        return lineMapper.selectList(new LambdaQueryWrapper<InvOtherInLine>()
                .eq(InvOtherInLine::getBookId, bookId)
                .eq(InvOtherInLine::getDocId, docId)
                .orderByAsc(InvOtherInLine::getLineNo));
    }

    private List<Long> warehouseIdsOf(InvOtherIn header, List<InvOtherInLine> lines) {
        List<Long> ids = new ArrayList<>();
        if (header.getWarehouseId() != null) {
            ids.add(header.getWarehouseId());
        }
        if (lines != null) {
            for (InvOtherInLine line : lines) {
                if (line.getWarehouseId() != null) {
                    ids.add(line.getWarehouseId());
                } else if (header.getWarehouseId() != null) {
                    ids.add(header.getWarehouseId());
                }
            }
        }
        return ids;
    }

    private void maskCosts(InvOtherIn header, List<InvOtherInLine> lines) {
        if (TenantContextHolder.require().canViewInventoryCost()) {
            return;
        }
        if (header != null) {
            header.setTotalAmount(null);
        }
        if (lines == null) {
            return;
        }
        for (InvOtherInLine line : lines) {
            line.setUnitCost(null);
            line.setAmount(null);
        }
    }

    private void validateLines(List<LineInput> lines) {
        if (lines == null || lines.isEmpty()) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "单据明细至少包含一行");
        }
        for (LineInput l : lines) {
            if (l.qty() == null || l.qty().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, "入库数量必须大于 0");
            }
            if (l.unitCost() == null || l.unitCost().compareTo(BigDecimal.ZERO) < 0) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, "入库单位成本不能为负");
            }
        }
    }

    private List<InvOtherInLine> buildLines(TenantContext ctx, InvOtherIn header, List<LineInput> inputs) {
        List<InvOtherInLine> list = new ArrayList<>(inputs.size());
        int lineNo = 1;
        for (LineInput l : inputs) {
            BigDecimal qty = l.qty().setScale(4, RoundingMode.HALF_UP);
            BigDecimal unitCost = l.unitCost().setScale(6, RoundingMode.HALF_UP);
            BigDecimal amount = qty.multiply(unitCost).setScale(2, RoundingMode.HALF_UP);

            InvOtherInLine entity = new InvOtherInLine();
            entity.setTenantId(ctx.tenantId());
            entity.setBookId(ctx.bookId());
            entity.setLineNo(lineNo++);
            entity.setWarehouseId(l.warehouseId() != null ? l.warehouseId() : header.getWarehouseId());
            entity.setSkuId(l.skuId());
            entity.setUnitId(l.unitId());
            entity.setQty(qty);
            entity.setUnitCost(unitCost);
            entity.setAmount(amount);
            entity.setRemark(l.remark());
            entity.setExtJson(l.extJson());
            list.add(entity);
        }
        return list;
    }

    private void assertDocTypeOpen(String internalDocType) {
        SystemConfigService cfg = systemConfigServiceProvider.getIfAvailable();
        if (cfg != null) {
            cfg.assertDocTypeOpen(internalDocType);
        }
    }
}
