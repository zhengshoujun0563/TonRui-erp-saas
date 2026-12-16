package com.shengyitong.erp.common.config;

/**
 * 新租户开通时的模块级初始化钩子（由 system / master 模块分别实现，保持模块化单体零反向 Mapper 依赖）。
 */
public interface TenantBootstrapHook {
    void onTenantBookCreated(Long tenantId, Long bookId, Long ownerMemberId, String tenantName);
}
