package com.shengyitong.erp.system.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@TableName("sys_init_partner")
public class SysInitPartner {
    @TableId
    private Long id;
    private Long tenantId;
    private Long bookId;
    private Long partnerId;
    private String direction;
    private LocalDate docDate;
    private BigDecimal initAmount;
    private BigDecimal otherAmount;
    private BigDecimal preAmount;
    private BigDecimal writtenOffAmount;
    private BigDecimal preWrittenOffAmount;
    private String remark;
    @Version
    private Integer version;
    private Long createdBy;
    private LocalDateTime createdAt;
    private Long updatedBy;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getBookId() { return bookId; }
    public void setBookId(Long bookId) { this.bookId = bookId; }
    public Long getPartnerId() { return partnerId; }
    public void setPartnerId(Long partnerId) { this.partnerId = partnerId; }
    public String getDirection() { return direction; }
    public void setDirection(String direction) { this.direction = direction; }
    public LocalDate getDocDate() { return docDate; }
    public void setDocDate(LocalDate docDate) { this.docDate = docDate; }
    public BigDecimal getInitAmount() { return initAmount; }
    public void setInitAmount(BigDecimal initAmount) { this.initAmount = initAmount; }
    public BigDecimal getOtherAmount() { return otherAmount; }
    public void setOtherAmount(BigDecimal otherAmount) { this.otherAmount = otherAmount; }
    public BigDecimal getPreAmount() { return preAmount; }
    public void setPreAmount(BigDecimal preAmount) { this.preAmount = preAmount; }
    public BigDecimal getWrittenOffAmount() { return writtenOffAmount; }
    public void setWrittenOffAmount(BigDecimal writtenOffAmount) { this.writtenOffAmount = writtenOffAmount; }
    public BigDecimal getPreWrittenOffAmount() { return preWrittenOffAmount; }
    public void setPreWrittenOffAmount(BigDecimal preWrittenOffAmount) { this.preWrittenOffAmount = preWrittenOffAmount; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
