package com.shengyitong.erp.system.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.Instant;

@TableName("sys_print_template")
public class SysPrintTemplate {
    @TableId
    private Long id;
    private Long tenantId;
    private Long bookId;
    private String docType;
    private String templateName;
    private String paperType;
    private String orientation;
    private BigDecimal paperWidthMm;
    private BigDecimal paperHeightMm;
    private BigDecimal marginTopMm;
    private BigDecimal marginBottomMm;
    private BigDecimal marginLeftMm;
    private BigDecimal marginRightMm;
    private Boolean isDefault;
    private Boolean isSystem;
    private String designJson;
    private Integer version;
    private Long createdBy;
    private Instant createdAt;
    private Long updatedBy;
    private Instant updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getBookId() { return bookId; }
    public void setBookId(Long bookId) { this.bookId = bookId; }
    public String getDocType() { return docType; }
    public void setDocType(String docType) { this.docType = docType; }
    public String getTemplateName() { return templateName; }
    public void setTemplateName(String templateName) { this.templateName = templateName; }
    public String getPaperType() { return paperType; }
    public void setPaperType(String paperType) { this.paperType = paperType; }
    public String getOrientation() { return orientation; }
    public void setOrientation(String orientation) { this.orientation = orientation; }
    public BigDecimal getPaperWidthMm() { return paperWidthMm; }
    public void setPaperWidthMm(BigDecimal paperWidthMm) { this.paperWidthMm = paperWidthMm; }
    public BigDecimal getPaperHeightMm() { return paperHeightMm; }
    public void setPaperHeightMm(BigDecimal paperHeightMm) { this.paperHeightMm = paperHeightMm; }
    public BigDecimal getMarginTopMm() { return marginTopMm; }
    public void setMarginTopMm(BigDecimal marginTopMm) { this.marginTopMm = marginTopMm; }
    public BigDecimal getMarginBottomMm() { return marginBottomMm; }
    public void setMarginBottomMm(BigDecimal marginBottomMm) { this.marginBottomMm = marginBottomMm; }
    public BigDecimal getMarginLeftMm() { return marginLeftMm; }
    public void setMarginLeftMm(BigDecimal marginLeftMm) { this.marginLeftMm = marginLeftMm; }
    public BigDecimal getMarginRightMm() { return marginRightMm; }
    public void setMarginRightMm(BigDecimal marginRightMm) { this.marginRightMm = marginRightMm; }
    public Boolean getIsDefault() { return isDefault; }
    public void setIsDefault(Boolean isDefault) { this.isDefault = isDefault; }
    public Boolean getIsSystem() { return isSystem; }
    public void setIsSystem(Boolean isSystem) { this.isSystem = isSystem; }
    public String getDesignJson() { return designJson; }
    public void setDesignJson(String designJson) { this.designJson = designJson; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
