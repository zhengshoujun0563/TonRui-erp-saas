package com.tonrui.erp.common.audit;

import com.tonrui.erp.common.context.TenantContext;
import com.tonrui.erp.common.context.TenantContextHolder;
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

    public void append(String moduleCode, String actionType, String resourceType,
                       Long resourceId, String resourceNo, Object beforeObj, Object afterObj) {
        TenantContext ctx = TenantContextHolder.require();
        SysAuditLog log = new SysAuditLog();
        log.setTenantId(ctx.tenantId());
        log.setBookId(ctx.bookId());
        log.setOperatorId(ctx.memberId());
        log.setOperatorName(ctx.displayName());
        log.setModuleCode(moduleCode);
        log.setActionType(actionType);
        log.setResourceType(resourceType);
        log.setResourceId(resourceId);
        log.setResourceNo(resourceNo);
        log.setBeforeJson(beforeObj == null ? null : objectMapper.writeValueAsString(beforeObj));
        log.setAfterJson(afterObj == null ? null : objectMapper.writeValueAsString(afterObj));
        log.setTraceId(UUID.randomUUID().toString());
        log.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
        mapper.insert(log);
    }
}
