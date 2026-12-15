package com.tonrui.erp.inventory.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tonrui.erp.common.api.BizException;
import com.tonrui.erp.common.api.ErrorCode;
import com.tonrui.erp.common.api.PageResult;
import com.tonrui.erp.common.audit.AuditLogService;
import com.tonrui.erp.common.context.TenantContext;
import com.tonrui.erp.common.context.TenantContextHolder;
import com.tonrui.erp.common.idempotency.IdempotencyService;
import com.tonrui.erp.document.service.DraftRestoreHandler;
import com.tonrui.erp.document.service.RecycleBinService;
import com.tonrui.erp.inventory.entity.InvOtherIn;
import com.tonrui.erp.inventory.entity.InvOtherInLine;
import com.tonrui.erp.inventory.mapper.InvOtherInLineMapper;
import com.tonrui.erp.inventory.mapper.InvOtherInMapper;
import com.tonrui.erp.platform.service.AuthService;
import com.tonrui.erp.system.service.CodeGeneratorService;
import com.tonrui.erp.system.service.PendingAuditChecker;
import com.tonrui.erp.system.service.SystemConfigService;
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

@Service
public class OtherStockInService implements DraftRestoreHandler, PendingAuditChecker {

    public record LineInput(Long warehouseId, Long skuId, Long unitId, BigDecimal qty, BigDecimal unitCost, String remark) {}
    public record CreateInput(String docNo, LocalDate bizDate, Long warehouseId, String reasonEnumCode,
                              Long handlerId, String remark, Integer version, List<LineInput> lines) {}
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

    public OtherStockInService(InvOtherInMapper headerMapper,
                               InvOtherInLineMapper lineMapper,
                               StockLedgerService stockLedgerService,
                               AuthService authService,
                               RecycleBinService recycleBinService,
                               IdempotencyService idempotencyService,
                               AuditLogService auditLogService,
                               CodeGeneratorService codeGeneratorService,
                               ObjectProvider<SystemConfigService> systemConfigServiceProvider,
                               ObjectMapper objectMapper) {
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
        Page<InvOtherIn> p = headerMapper.selectPage(new Page<>(page, size), qw);
        return new PageResult<>(p.getRecords(), p.getTotal(), page, size);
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
        List<InvOtherInLine> lines = lineMapper.selectList(new LambdaQueryWrapper<InvOtherInLine>()
                .eq(InvOtherInLine::getBookId, ctx.bookId())
                .eq(InvOtherInLine::getDocId, id)
                .orderByAsc(InvOtherInLine::getLineNo));
        return new DocDetail(header, lines, false);
    }

    @Transactional
    public DocDetail createDraft(CreateInput input) {
        TenantContext ctx = TenantContextHolder.require();
        authService.assertDateNotLocked(input.bizDate());
        validateLines(input.lines());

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
        header.setTemplateVersion(1);
        header.setRemark(input.remark());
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
        return new DocDetail(header, builtLines, false);
    }

    @Transactional
    public DocDetail submit(Long id, String idemKey) {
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

        List<InvOtherInLine> lines = lineMapper.selectList(new LambdaQueryWrapper<InvOtherInLine>()
                .eq(InvOtherInLine::getBookId, ctx.bookId())
                .eq(InvOtherInLine::getDocId, id)
                .orderByAsc(InvOtherInLine::getLineNo));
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
        return new DocDetail(header, lines, false);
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
            list.add(entity);
        }
        return list;
    }
}
