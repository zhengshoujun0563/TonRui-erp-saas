package com.shengyitong.erp.system.service;

/**
 * 审核设置关审前置检查接口：由各单据模块实现，避免 system 模块反向依赖业务表 Mapper。
 */
public interface PendingAuditChecker {
    boolean supports(String docType);
    long countPendingAudit(Long tenantId, Long bookId);
}
