package com.shengyitong.erp.document.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.shengyitong.erp.common.api.BizException;
import com.shengyitong.erp.common.api.ErrorCode;
import com.shengyitong.erp.common.audit.AuditLogService;
import com.shengyitong.erp.common.context.TenantContext;
import com.shengyitong.erp.common.context.TenantContextHolder;
import com.shengyitong.erp.document.entity.DocRecycleIndex;
import com.shengyitong.erp.document.mapper.DocRecycleIndexMapper;
import com.shengyitong.erp.inventory.entity.InvOtherIn;
import com.shengyitong.erp.inventory.entity.InvOtherInLine;
import com.shengyitong.erp.inventory.mapper.InvOtherInLineMapper;
import com.shengyitong.erp.inventory.mapper.InvOtherInMapper;
import com.shengyitong.erp.platform.service.DataScopeService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 单据回收站服务（SYS-34 / BR-SYS-010）：严格仅容纳 DRAFT 草稿软删（保留 180 天），支持恢复回草稿与彻底清理。
 */
@Service
public class RecycleBinService {

    private final DocRecycleIndexMapper mapper;
    private final AuditLogService auditLogService;
    private final ObjectProvider<DraftRestoreHandler> restoreHandlers;
    private final DataScopeService dataScopeService;
    private final InvOtherInMapper otherInMapper;
    private final InvOtherInLineMapper otherInLineMapper;
    private final ObjectProvider<RecycleScopeProbe> scopeProbes;

    public RecycleBinService(DocRecycleIndexMapper mapper,
                             AuditLogService auditLogService,
                             ObjectProvider<DraftRestoreHandler> restoreHandlers,
                             DataScopeService dataScopeService,
                             InvOtherInMapper otherInMapper,
                             InvOtherInLineMapper otherInLineMapper,
                             ObjectProvider<RecycleScopeProbe> scopeProbes) {
        this.mapper = mapper;
        this.auditLogService = auditLogService;
        this.restoreHandlers = restoreHandlers;
        this.dataScopeService = dataScopeService;
        this.otherInMapper = otherInMapper;
        this.otherInLineMapper = otherInLineMapper;
        this.scopeProbes = scopeProbes;
    }

    public void recordDraftDeletion(String moduleCode, String docType, Long docId, String docNo,
                                    LocalDate bizDate, BigDecimal totalAmount) {
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        DocRecycleIndex idx = new DocRecycleIndex();
        idx.setTenantId(ctx.tenantId());
        idx.setBookId(ctx.bookId());
        idx.setModuleCode(moduleCode);
        idx.setDocType(docType);
        idx.setDocId(docId);
        idx.setDocNo(docNo);
        idx.setBizDate(bizDate);
        idx.setTotalAmount(totalAmount == null ? BigDecimal.ZERO : totalAmount);
        idx.setCreatedByName(ctx.displayName());
        idx.setDeletedBy(ctx.memberId());
        idx.setDeletedByName(ctx.displayName());
        idx.setDeletedAt(now);
        idx.setExpireAt(now.plusDays(180));
        mapper.insert(idx);
    }

    public List<DocRecycleIndex> listInBin() {
        TenantContext ctx = TenantContextHolder.require();
        List<DocRecycleIndex> rows = mapper.selectList(new LambdaQueryWrapper<DocRecycleIndex>()
                .eq(DocRecycleIndex::getBookId, ctx.bookId())
                .orderByDesc(DocRecycleIndex::getDeletedAt));
        if (dataScopeService.documentsOpen()) {
            maskRecycleAmounts(rows);
            maskPurchaseAmounts(rows);
            return rows;
        }
        List<DocRecycleIndex> visible = new ArrayList<>();
        for (DocRecycleIndex row : rows) {
            DataScopeService.DocAccess access = recycleAccess(ctx.bookId(), row);
            if (access == DataScopeService.DocAccess.HIDDEN) {
                continue;
            }
            if (access == DataScopeService.DocAccess.PARTIAL || !ctx.canViewInventoryCost() && isInventoryDoc(row.getDocType())) {
                row.setTotalAmount(null);
            }
            if (!ctx.canViewPurchasePrice() && isPurchaseMoneyDoc(row.getDocType())) {
                row.setTotalAmount(null);
            }
            visible.add(row);
        }
        return visible;
    }

    @Transactional
    public Map<String, Object> restore(Long recycleId) {
        TenantContext ctx = TenantContextHolder.require();
        DocRecycleIndex idx = mapper.selectOne(new LambdaQueryWrapper<DocRecycleIndex>()
                .eq(DocRecycleIndex::getBookId, ctx.bookId())
                .eq(DocRecycleIndex::getId, recycleId));
        if (idx == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "回收站记录不存在或已处理");
        }
        assertRecycleOperable(ctx.bookId(), idx);
        DraftRestoreHandler handler = restoreHandlers.orderedStream()
                .filter(h -> h.supports(idx.getDocType()))
                .findFirst()
                .orElseThrow(() -> new BizException(ErrorCode.ERR_BAD_REQUEST, "暂不支持恢复该单据类型：" + idx.getDocType()));
        handler.restoreDraft(idx.getDocId());
        mapper.deleteById(idx.getId());
        auditLogService.append("DOCUMENT", "RECYCLE_RESTORE", idx.getDocType(), idx.getDocId(), idx.getDocNo(),
                Map.of("inBin", true), Map.of("restored", true));
        return Map.of("id", idx.getId(), "docId", idx.getDocId(), "docNo", idx.getDocNo(), "status", "RESTORED");
    }

    @Transactional
    public Map<String, Object> purge(Long recycleId) {
        TenantContext ctx = TenantContextHolder.require();
        DocRecycleIndex idx = mapper.selectOne(new LambdaQueryWrapper<DocRecycleIndex>()
                .eq(DocRecycleIndex::getBookId, ctx.bookId())
                .eq(DocRecycleIndex::getId, recycleId));
        if (idx == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "回收站记录不存在或已处理");
        }
        assertRecycleOperable(ctx.bookId(), idx);
        restoreHandlers.orderedStream()
                .filter(h -> h.supports(idx.getDocType()))
                .findFirst()
                .ifPresent(h -> h.purgeDraft(idx.getDocId()));
        mapper.deleteById(idx.getId());
        auditLogService.append("DOCUMENT", "RECYCLE_PURGE", idx.getDocType(), idx.getDocId(), idx.getDocNo(),
                Map.of("inBin", true), Map.of("purged", true));
        return Map.of("id", idx.getId(), "docNo", idx.getDocNo(), "status", "PURGED");
    }

    private void maskRecycleAmounts(List<DocRecycleIndex> rows) {
        if (TenantContextHolder.require().canViewInventoryCost()) {
            return;
        }
        for (DocRecycleIndex row : rows) {
            if (isInventoryDoc(row.getDocType())) {
                row.setTotalAmount(null);
            }
        }
    }

    private void maskPurchaseAmounts(List<DocRecycleIndex> rows) {
        if (TenantContextHolder.require().canViewPurchasePrice()) {
            return;
        }
        for (DocRecycleIndex row : rows) {
            if (isPurchaseMoneyDoc(row.getDocType())) {
                row.setTotalAmount(null);
            }
        }
    }

    private static boolean isInventoryDoc(String docType) {
        return "INV_OTHER_IN".equals(docType) || "OTHER_STOCK_IN".equals(docType);
    }

    private static boolean isPurchaseMoneyDoc(String docType) {
        return "PO".equals(docType) || "PUR_RECEIPT".equals(docType) || "PUR_RETURN".equals(docType)
                || "FIN_PAYMENT".equals(docType) || "FIN_PRE_AP_OFFSET".equals(docType);
    }

    private void assertRecycleOperable(Long bookId, DocRecycleIndex idx) {
        if (dataScopeService.documentsOpen()) {
            return;
        }
        DataScopeService.DocAccess access = recycleAccess(bookId, idx);
        if (access == DataScopeService.DocAccess.HIDDEN) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "回收站记录不存在或已处理");
        }
        if (access == DataScopeService.DocAccess.PARTIAL) {
            throw new BizException(ErrorCode.ERR_DOC_PARTIAL_PERM_READONLY);
        }
    }

    private DataScopeService.DocAccess recycleAccess(Long bookId, DocRecycleIndex idx) {
        if (idx.getDocType() == null) {
            return DataScopeService.DocAccess.HIDDEN;
        }
        if (!"INV_OTHER_IN".equals(idx.getDocType()) && !"OTHER_STOCK_IN".equals(idx.getDocType())) {
            for (RecycleScopeProbe probe : scopeProbes.orderedStream().toList()) {
                if (probe.supports(idx.getDocType())) {
                    return probe.assess(bookId, idx.getDocId());
                }
            }
            return DataScopeService.DocAccess.HIDDEN;
        }
        InvOtherIn header = otherInMapper.selectOne(new LambdaQueryWrapper<InvOtherIn>()
                .eq(InvOtherIn::getBookId, bookId)
                .eq(InvOtherIn::getId, idx.getDocId()));
        if (header == null) {
            return DataScopeService.DocAccess.HIDDEN;
        }
        List<Long> warehouseIds = new ArrayList<>();
        if (header.getWarehouseId() != null) {
            warehouseIds.add(header.getWarehouseId());
        }
        List<InvOtherInLine> lines = otherInLineMapper.selectList(new LambdaQueryWrapper<InvOtherInLine>()
                .eq(InvOtherInLine::getBookId, bookId)
                .eq(InvOtherInLine::getDocId, header.getId()));
        for (InvOtherInLine line : lines) {
            if (line.getWarehouseId() != null) {
                warehouseIds.add(line.getWarehouseId());
            }
        }
        return dataScopeService.assessDocument(header.getCreatedBy(), warehouseIds);
    }
}
