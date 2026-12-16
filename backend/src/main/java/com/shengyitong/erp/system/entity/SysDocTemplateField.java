package com.shengyitong.erp.system.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("sys_doc_template_field")
public class SysDocTemplateField {
    @TableId
    private Long id;
    private Long tenantId;
    private Long bookId;
    private Long templateId;
    private String section;
    private String fieldKey;
    private String baseLabel;
    private String displayName;
    private String printName;
    private String defaultValue;
    private String dataType;
    private String enumTypeCode;
    private String refSource;
    private String parentFieldKey;
    private String helpTip;
    private Boolean isCustom;
    private Boolean isCore;
    private Boolean isSystemReadonly;
    private Boolean visible;
    private Boolean required;
    private Boolean readonly;
    private Integer colWidth;
    private Integer colSpan;
    private String fixedPos;
    private Boolean showSum;
    private Integer sortOrder;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getBookId() { return bookId; }
    public void setBookId(Long bookId) { this.bookId = bookId; }
    public Long getTemplateId() { return templateId; }
    public void setTemplateId(Long templateId) { this.templateId = templateId; }
    public String getSection() { return section; }
    public void setSection(String section) { this.section = section; }
    public String getFieldKey() { return fieldKey; }
    public void setFieldKey(String fieldKey) { this.fieldKey = fieldKey; }
    public String getBaseLabel() { return baseLabel; }
    public void setBaseLabel(String baseLabel) { this.baseLabel = baseLabel; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public String getPrintName() { return printName; }
    public void setPrintName(String printName) { this.printName = printName; }
    public String getDefaultValue() { return defaultValue; }
    public void setDefaultValue(String defaultValue) { this.defaultValue = defaultValue; }
    public String getDataType() { return dataType; }
    public void setDataType(String dataType) { this.dataType = dataType; }
    public String getEnumTypeCode() { return enumTypeCode; }
    public void setEnumTypeCode(String enumTypeCode) { this.enumTypeCode = enumTypeCode; }
    public String getRefSource() { return refSource; }
    public void setRefSource(String refSource) { this.refSource = refSource; }
    public String getParentFieldKey() { return parentFieldKey; }
    public void setParentFieldKey(String parentFieldKey) { this.parentFieldKey = parentFieldKey; }
    public String getHelpTip() { return helpTip; }
    public void setHelpTip(String helpTip) { this.helpTip = helpTip; }
    public Boolean getIsCustom() { return isCustom; }
    public void setIsCustom(Boolean isCustom) { this.isCustom = isCustom; }
    public Boolean getIsCore() { return isCore; }
    public void setIsCore(Boolean isCore) { this.isCore = isCore; }
    public Boolean getIsSystemReadonly() { return isSystemReadonly; }
    public void setIsSystemReadonly(Boolean isSystemReadonly) { this.isSystemReadonly = isSystemReadonly; }
    public Boolean getVisible() { return visible; }
    public void setVisible(Boolean visible) { this.visible = visible; }
    public Boolean getRequired() { return required; }
    public void setRequired(Boolean required) { this.required = required; }
    public Boolean getReadonly() { return readonly; }
    public void setReadonly(Boolean readonly) { this.readonly = readonly; }
    public Integer getColWidth() { return colWidth; }
    public void setColWidth(Integer colWidth) { this.colWidth = colWidth; }
    public Integer getColSpan() { return colSpan; }
    public void setColSpan(Integer colSpan) { this.colSpan = colSpan; }
    public String getFixedPos() { return fixedPos; }
    public void setFixedPos(String fixedPos) { this.fixedPos = fixedPos; }
    public Boolean getShowSum() { return showSum; }
    public void setShowSum(Boolean showSum) { this.showSum = showSum; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
}
