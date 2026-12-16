package com.shengyitong.erp.system.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.time.LocalDateTime;

@TableName("sys_code_rule")
public class SysCodeRule {
    @TableId
    private Long id;
    private Long tenantId;
    private Long bookId;
    private String targetCategory;
    private String targetType;
    private String codingMode;
    private String prefix1Type;
    private String prefix1Val;
    private String prefix2Type;
    private String prefix2Val;
    private String prefix3Type;
    private String prefix3Val;
    private Integer seqLength;
    private Integer seqStart;
    private String resetCycle;
    private String sepChar;
    private Boolean autoFillGap;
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
    public String getTargetCategory() { return targetCategory; }
    public void setTargetCategory(String targetCategory) { this.targetCategory = targetCategory; }
    public String getTargetType() { return targetType; }
    public void setTargetType(String targetType) { this.targetType = targetType; }
    public String getCodingMode() { return codingMode; }
    public void setCodingMode(String codingMode) { this.codingMode = codingMode; }
    public String getPrefix1Type() { return prefix1Type; }
    public void setPrefix1Type(String prefix1Type) { this.prefix1Type = prefix1Type; }
    public String getPrefix1Val() { return prefix1Val; }
    public void setPrefix1Val(String prefix1Val) { this.prefix1Val = prefix1Val; }
    public String getPrefix2Type() { return prefix2Type; }
    public void setPrefix2Type(String prefix2Type) { this.prefix2Type = prefix2Type; }
    public String getPrefix2Val() { return prefix2Val; }
    public void setPrefix2Val(String prefix2Val) { this.prefix2Val = prefix2Val; }
    public String getPrefix3Type() { return prefix3Type; }
    public void setPrefix3Type(String prefix3Type) { this.prefix3Type = prefix3Type; }
    public String getPrefix3Val() { return prefix3Val; }
    public void setPrefix3Val(String prefix3Val) { this.prefix3Val = prefix3Val; }
    public Integer getSeqLength() { return seqLength; }
    public void setSeqLength(Integer seqLength) { this.seqLength = seqLength; }
    public Integer getSeqStart() { return seqStart; }
    public void setSeqStart(Integer seqStart) { this.seqStart = seqStart; }
    public String getResetCycle() { return resetCycle; }
    public void setResetCycle(String resetCycle) { this.resetCycle = resetCycle; }
    public String getSepChar() { return sepChar; }
    public void setSepChar(String sepChar) { this.sepChar = sepChar; }
    public Boolean getAutoFillGap() { return autoFillGap; }
    public void setAutoFillGap(Boolean autoFillGap) { this.autoFillGap = autoFillGap; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
