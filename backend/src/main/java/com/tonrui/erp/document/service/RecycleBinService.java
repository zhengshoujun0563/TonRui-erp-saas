package com.tonrui.erp.document.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tonrui.erp.common.api.PageResult;
import com.tonrui.erp.common.context.TenantContext;
import com.tonrui.erp.common.context.TenantContextHolder;
import com.tonrui.erp.document.entity.DocRecycleIndex;
import com.tonrui.erp.document.mapper.DocRecycleIndexMapper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Service
public class RecycleBinService {

    private final DocRecycleIndexMapper mapper;

    public RecycleBinService(DocRecycleIndexMapper mapper) {
        this.mapper = mapper;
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
        idx.setTotalAmount(totalAmount);
        idx.setCreatedByName(ctx.displayName());
        idx.setDeletedBy(ctx.memberId());
        idx.setDeletedByName(ctx.displayName());
        idx.setDeletedAt(now);
        idx.setExpireAt(now.plusDays(180));
        mapper.insert(idx);
    }

    public PageResult<DocRecycleIndex> page(long page, long size, String moduleCode, String docType) {
        TenantContext ctx = TenantContextHolder.require();
        LambdaQueryWrapper<DocRecycleIndex> qw = new LambdaQueryWrapper<DocRecycleIndex>()
                .eq(DocRecycleIndex::getBookId, ctx.bookId());
        if (moduleCode != null && !moduleCode.isBlank()) {
            qw.eq(DocRecycleIndex::getModuleCode, moduleCode);
        }
        if (docType != null && !docType.isBlank()) {
            qw.eq(DocRecycleIndex::getDocType, docType);
        }
        qw.orderByDesc(DocRecycleIndex::getDeletedAt);
        Page<DocRecycleIndex> p = mapper.selectPage(new Page<>(page, size), qw);
        return new PageResult<>(p.getRecords(), p.getTotal(), page, size);
    }
}
