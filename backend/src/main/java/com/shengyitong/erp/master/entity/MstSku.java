package com.shengyitong.erp.master.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName("mst_sku")
public class MstSku {
    @TableId
    private Long id;
    private Long tenantId;
    private Long bookId;
    private String skuCode;
    private String skuName;
    private String spec;
    private String aliasName;
    private String mnemonicCode;
    private String barcode;
    private String auxBarcode;
    private String barcodeType;
    private Long categoryId;
    private Long brandId;
    private String skuType;
    private String costingMethod;
    private String originPlace;
    private Long defaultSupplierId;
    private Long baseUnitId;
    private Boolean multiUnitEnabled;
    private Long auxUnitId;
    private BigDecimal auxConvertRate;
    private String auxUnitName;
    private String purchaseUnitName;
    private String saleUnitName;
    private String stockUnitName;
    private BigDecimal weight;
    private BigDecimal volume;
    private BigDecimal refPurchasePrice;
    private BigDecimal lastPurchasePrice;
    private BigDecimal refSalePrice;
    private BigDecimal wholesalePrice;
    private BigDecimal tier1Price;
    private BigDecimal tier2Price;
    private BigDecimal memberPrice;
    private BigDecimal refCost;
    private BigDecimal minSalePrice;
    private BigDecimal taxRate;
    private String taxCategoryCode;
    private Long defaultWhId;
    private String binLocation;
    private BigDecimal minStockQty;
    private BigDecimal maxStockQty;
    private Boolean batchManaged;
    private Boolean shelfLifeManaged;
    private Integer shelfLifeDays;
    private Integer warningDays;
    private Boolean serialManaged;
    private String remark;
    private String status;
    private String extJson;
    @Version
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getBookId() { return bookId; }
    public void setBookId(Long bookId) { this.bookId = bookId; }
    public String getSkuCode() { return skuCode; }
    public void setSkuCode(String skuCode) { this.skuCode = skuCode; }
    public String getSkuName() { return skuName; }
    public void setSkuName(String skuName) { this.skuName = skuName; }
    public String getSpec() { return spec; }
    public void setSpec(String spec) { this.spec = spec; }
    public String getAliasName() { return aliasName; }
    public void setAliasName(String aliasName) { this.aliasName = aliasName; }
    public String getMnemonicCode() { return mnemonicCode; }
    public void setMnemonicCode(String mnemonicCode) { this.mnemonicCode = mnemonicCode; }
    public String getBarcode() { return barcode; }
    public void setBarcode(String barcode) { this.barcode = barcode; }
    public String getAuxBarcode() { return auxBarcode; }
    public void setAuxBarcode(String auxBarcode) { this.auxBarcode = auxBarcode; }
    public String getBarcodeType() { return barcodeType; }
    public void setBarcodeType(String barcodeType) { this.barcodeType = barcodeType; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public Long getBrandId() { return brandId; }
    public void setBrandId(Long brandId) { this.brandId = brandId; }
    public String getSkuType() { return skuType; }
    public void setSkuType(String skuType) { this.skuType = skuType; }
    public String getCostingMethod() { return costingMethod; }
    public void setCostingMethod(String costingMethod) { this.costingMethod = costingMethod; }
    public String getOriginPlace() { return originPlace; }
    public void setOriginPlace(String originPlace) { this.originPlace = originPlace; }
    public Long getDefaultSupplierId() { return defaultSupplierId; }
    public void setDefaultSupplierId(Long defaultSupplierId) { this.defaultSupplierId = defaultSupplierId; }
    public Long getBaseUnitId() { return baseUnitId; }
    public void setBaseUnitId(Long baseUnitId) { this.baseUnitId = baseUnitId; }
    public Boolean getMultiUnitEnabled() { return multiUnitEnabled; }
    public void setMultiUnitEnabled(Boolean multiUnitEnabled) { this.multiUnitEnabled = multiUnitEnabled; }
    public Long getAuxUnitId() { return auxUnitId; }
    public void setAuxUnitId(Long auxUnitId) { this.auxUnitId = auxUnitId; }
    public BigDecimal getAuxConvertRate() { return auxConvertRate; }
    public void setAuxConvertRate(BigDecimal auxConvertRate) { this.auxConvertRate = auxConvertRate; }
    public String getAuxUnitName() { return auxUnitName; }
    public void setAuxUnitName(String auxUnitName) { this.auxUnitName = auxUnitName; }
    public String getPurchaseUnitName() { return purchaseUnitName; }
    public void setPurchaseUnitName(String purchaseUnitName) { this.purchaseUnitName = purchaseUnitName; }
    public String getSaleUnitName() { return saleUnitName; }
    public void setSaleUnitName(String saleUnitName) { this.saleUnitName = saleUnitName; }
    public String getStockUnitName() { return stockUnitName; }
    public void setStockUnitName(String stockUnitName) { this.stockUnitName = stockUnitName; }
    public BigDecimal getWeight() { return weight; }
    public void setWeight(BigDecimal weight) { this.weight = weight; }
    public BigDecimal getVolume() { return volume; }
    public void setVolume(BigDecimal volume) { this.volume = volume; }
    public BigDecimal getRefPurchasePrice() { return refPurchasePrice; }
    public void setRefPurchasePrice(BigDecimal refPurchasePrice) { this.refPurchasePrice = refPurchasePrice; }
    public BigDecimal getLastPurchasePrice() { return lastPurchasePrice; }
    public void setLastPurchasePrice(BigDecimal lastPurchasePrice) { this.lastPurchasePrice = lastPurchasePrice; }
    public BigDecimal getRefSalePrice() { return refSalePrice; }
    public void setRefSalePrice(BigDecimal refSalePrice) { this.refSalePrice = refSalePrice; }
    public BigDecimal getWholesalePrice() { return wholesalePrice; }
    public void setWholesalePrice(BigDecimal wholesalePrice) { this.wholesalePrice = wholesalePrice; }
    public BigDecimal getTier1Price() { return tier1Price; }
    public void setTier1Price(BigDecimal tier1Price) { this.tier1Price = tier1Price; }
    public BigDecimal getTier2Price() { return tier2Price; }
    public void setTier2Price(BigDecimal tier2Price) { this.tier2Price = tier2Price; }
    public BigDecimal getMemberPrice() { return memberPrice; }
    public void setMemberPrice(BigDecimal memberPrice) { this.memberPrice = memberPrice; }
    public BigDecimal getRefCost() { return refCost; }
    public void setRefCost(BigDecimal refCost) { this.refCost = refCost; }
    public BigDecimal getMinSalePrice() { return minSalePrice; }
    public void setMinSalePrice(BigDecimal minSalePrice) { this.minSalePrice = minSalePrice; }
    public BigDecimal getTaxRate() { return taxRate; }
    public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }
    public String getTaxCategoryCode() { return taxCategoryCode; }
    public void setTaxCategoryCode(String taxCategoryCode) { this.taxCategoryCode = taxCategoryCode; }
    public Long getDefaultWhId() { return defaultWhId; }
    public void setDefaultWhId(Long defaultWhId) { this.defaultWhId = defaultWhId; }
    public String getBinLocation() { return binLocation; }
    public void setBinLocation(String binLocation) { this.binLocation = binLocation; }
    public BigDecimal getMinStockQty() { return minStockQty; }
    public void setMinStockQty(BigDecimal minStockQty) { this.minStockQty = minStockQty; }
    public BigDecimal getMaxStockQty() { return maxStockQty; }
    public void setMaxStockQty(BigDecimal maxStockQty) { this.maxStockQty = maxStockQty; }
    public Boolean getBatchManaged() { return batchManaged; }
    public void setBatchManaged(Boolean batchManaged) { this.batchManaged = batchManaged; }
    public Boolean getShelfLifeManaged() { return shelfLifeManaged; }
    public void setShelfLifeManaged(Boolean shelfLifeManaged) { this.shelfLifeManaged = shelfLifeManaged; }
    public Integer getShelfLifeDays() { return shelfLifeDays; }
    public void setShelfLifeDays(Integer shelfLifeDays) { this.shelfLifeDays = shelfLifeDays; }
    public Integer getWarningDays() { return warningDays; }
    public void setWarningDays(Integer warningDays) { this.warningDays = warningDays; }
    public Boolean getSerialManaged() { return serialManaged; }
    public void setSerialManaged(Boolean serialManaged) { this.serialManaged = serialManaged; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getExtJson() { return extJson; }
    public void setExtJson(String extJson) { this.extJson = extJson; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
