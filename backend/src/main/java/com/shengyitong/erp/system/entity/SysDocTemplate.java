package com.shengyitong.erp.system.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("sys_doc_template")
public class SysDocTemplate {
    @TableId
    private Long id;
    private Long tenantId;
    private Long bookId;
    private String docType;
    private Integer templateVersion;
    private Boolean isActive;
    private String memoryConfigJson;
    private String layoutConfigJson;
    private Long createdBy;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getBookId() { return bookId; }
    public void setBookId(Long bookId) { this.bookId = bookId; }
    public String getDocType() { return docType; }
    public void setDocType(String docType) { this.docType = docType; }
    public Integer getTemplateVersion() { return templateVersion; }
    public void setTemplateVersion(Integer templateVersion) { this.templateVersion = templateVersion; }
    public Boolean getIsActive() { return isActive; }
    public void setIsActive(Boolean isActive) { this.isActive = isActive; }
    public String getMemoryConfigJson() { return memoryConfigJson; }
    public void setMemoryConfigJson(String memoryConfigJson) { this.memoryConfigJson = memoryConfigJson; }
    public String getLayoutConfigJson() { return layoutConfigJson; }
    public void setLayoutConfigJson(String layoutConfigJson) { this.layoutConfigJson = layoutConfigJson; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
