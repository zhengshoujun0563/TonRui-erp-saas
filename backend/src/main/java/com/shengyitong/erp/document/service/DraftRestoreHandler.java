package com.shengyitong.erp.document.service;

/**
 * 草稿恢复与彻底清理回调接口：由各单据模块实现，避免 document 模块直接依赖具体单据表 Mapper。
 */
public interface DraftRestoreHandler {
    boolean supports(String docType);
    void restoreDraft(Long docId);
    void purgeDraft(Long docId);
}
