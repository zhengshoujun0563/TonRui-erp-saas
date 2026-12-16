package com.shengyitong.erp.common.audit;

import com.shengyitong.erp.common.context.TenantContext;
import com.shengyitong.erp.common.context.TenantContextHolder;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

/**
 * 只追加系统操作日志（SYS-32，无任何删除与更新方法）。
 */
@Service
public class AuditLogService {

    private final SysAuditLogMapper mapper;
    private final ObjectMapper objectMapper;

    public AuditLogService(SysAuditLogMapper mapper, ObjectMapper objectMapper) {
        this.mapper = mapper;
        this.objectMapper = objectMapper;
    }

    public void append(String moduleCode, String actionCode, String resourceType,
                       Long resourceId, String resourceNo, Object beforeObj, Object afterObj) {
        TenantContext ctx = TenantContextHolder.require();
        SysAuditLog log = new SysAuditLog();
        log.setTenantId(ctx.tenantId());
        log.setBookId(ctx.bookId());
        log.setTraceId(UUID.randomUUID().toString());
        log.setModuleCode(moduleCode);
        log.setActionCode(actionCode);
        log.setResourceType(resourceType);
        log.setResourceId(resourceId);
        log.setResourceNo(resourceNo);
        log.setOperatorId(ctx.memberId());
        log.setOperatorName(ctx.displayName());
        log.setSummary(actionCode + " " + resourceType + " " + (resourceNo == null ? "" : resourceNo));
        log.setBeforeSnapshotJson(beforeObj == null ? null : objectMapper.writeValueAsString(beforeObj));
        log.setAfterSnapshotJson(afterObj == null ? null : objectMapper.writeValueAsString(afterObj));
        log.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
        mapper.insert(log);
    }
}
