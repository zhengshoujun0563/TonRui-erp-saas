package com.tonrui.erp.document.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tonrui.erp.common.api.BizException;
import com.tonrui.erp.common.api.ErrorCode;
import com.tonrui.erp.common.audit.AuditLogService;
import com.tonrui.erp.common.context.TenantContext;
import com.tonrui.erp.common.context.TenantContextHolder;
import com.tonrui.erp.document.entity.DocRecycleIndex;
import com.tonrui.erp.document.mapper.DocRecycleIndexMapper;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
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

    public RecycleBinService(DocRecycleIndexMapper mapper,
                             AuditLogService auditLogService,
                             ObjectProvider<DraftRestoreHandler> restoreHandlers) {
        this.mapper = mapper;
        this.auditLogService = auditLogService;
        this.restoreHandlers = restoreHandlers;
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
        return mapper.selectList(new LambdaQueryWrapper<DocRecycleIndex>()
                .eq(DocRecycleIndex::getBookId, ctx.bookId())
                .orderByDesc(DocRecycleIndex::getDeletedAt));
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
        restoreHandlers.orderedStream()
                .filter(h -> h.supports(idx.getDocType()))
                .findFirst()
                .ifPresent(h -> h.purgeDraft(idx.getDocId()));
        mapper.deleteById(idx.getId());
        auditLogService.append("DOCUMENT", "RECYCLE_PURGE", idx.getDocType(), idx.getDocId(), idx.getDocNo(),
                Map.of("inBin", true), Map.of("purged", true));
        return Map.of("id", idx.getId(), "docNo", idx.getDocNo(), "status", "PURGED");
    }
}
