package com.shengyitong.erp.document.service;

import com.shengyitong.erp.platform.service.DataScopeService;

/**
 * 回收站按单据类型回查数据权限。实现类只依赖 Mapper，避免回收站与业务服务互相引用。
 */
public interface RecycleScopeProbe {
    boolean supports(String docType);

    DataScopeService.DocAccess assess(Long bookId, Long docId);
}
