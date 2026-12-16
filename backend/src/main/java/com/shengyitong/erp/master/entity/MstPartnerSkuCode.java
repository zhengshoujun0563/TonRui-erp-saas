package com.shengyitong.erp.master.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName("mst_partner_sku_code")
public class MstPartnerSkuCode {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long bookId;
    private String mappingMode;
    private Long partnerId;
    private String partnerCatName;
    private Long skuId;
    private String unitName;
    private String partnerSkuCode;
    private String partnerSkuName;
    private String partnerSkuSpec;
    private String partnerBarcode;
    private BigDecimal agreedPrice;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getBookId() { return bookId; }
    public void setBookId(Long bookId) { this.bookId = bookId; }
    public String getMappingMode() { return mappingMode; }
    public void setMappingMode(String mappingMode) { this.mappingMode = mappingMode; }
    public Long getPartnerId() { return partnerId; }
    public void setPartnerId(Long partnerId) { this.partnerId = partnerId; }
    public String getPartnerCatName() { return partnerCatName; }
    public void setPartnerCatName(String partnerCatName) { this.partnerCatName = partnerCatName; }
    public Long getSkuId() { return skuId; }
    public void setSkuId(Long skuId) { this.skuId = skuId; }
    public String getUnitName() { return unitName; }
    public void setUnitName(String unitName) { this.unitName = unitName; }
    public String getPartnerSkuCode() { return partnerSkuCode; }
    public void setPartnerSkuCode(String partnerSkuCode) { this.partnerSkuCode = partnerSkuCode; }
    public String getPartnerSkuName() { return partnerSkuName; }
    public void setPartnerSkuName(String partnerSkuName) { this.partnerSkuName = partnerSkuName; }
    public String getPartnerSkuSpec() { return partnerSkuSpec; }
    public void setPartnerSkuSpec(String partnerSkuSpec) { this.partnerSkuSpec = partnerSkuSpec; }
    public String getPartnerBarcode() { return partnerBarcode; }
    public void setPartnerBarcode(String partnerBarcode) { this.partnerBarcode = partnerBarcode; }
    public BigDecimal getAgreedPrice() { return agreedPrice; }
    public void setAgreedPrice(BigDecimal agreedPrice) { this.agreedPrice = agreedPrice; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
