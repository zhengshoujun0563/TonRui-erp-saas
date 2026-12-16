package com.shengyitong.erp.system.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.time.LocalDateTime;

@TableName("sys_audit_setting")
public class SysAuditSetting {
    @TableId
    private Long id;
    private Long tenantId;
    private Long bookId;
    private String moduleCode;
    private String docType;
    private Boolean auditEnabled;
    private Boolean isSystemLocked;
    @Version
    private Integer version;
    private Long updatedBy;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getBookId() { return bookId; }
    public void setBookId(Long bookId) { this.bookId = bookId; }
    public String getModuleCode() { return moduleCode; }
    public void setModuleCode(String moduleCode) { this.moduleCode = moduleCode; }
    public String getDocType() { return docType; }
    public void setDocType(String docType) { this.docType = docType; }
    public Boolean getAuditEnabled() { return auditEnabled; }
    public void setAuditEnabled(Boolean auditEnabled) { this.auditEnabled = auditEnabled; }
    public Boolean getIsSystemLocked() { return isSystemLocked; }
    public void setIsSystemLocked(Boolean isSystemLocked) { this.isSystemLocked = isSystemLocked; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
