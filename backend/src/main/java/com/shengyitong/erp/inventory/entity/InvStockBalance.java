package com.shengyitong.erp.inventory.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName("inv_stock_balance")
public class InvStockBalance {
    @TableId
    private Long id;
    private Long tenantId;
    private Long bookId;
    private Long warehouseId;
    private Long skuId;
    private BigDecimal onHandQty;
    private BigDecimal totalCost;
    private BigDecimal avgUnitCost;
    private BigDecimal inTransitQty;
    private BigDecimal reservedQty;
    private BigDecimal lastInUnitCost;
    private Boolean costAbnormalFlag;
    @Version
    private Integer version;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getBookId() { return bookId; }
    public void setBookId(Long bookId) { this.bookId = bookId; }
    public Long getWarehouseId() { return warehouseId; }
    public void setWarehouseId(Long warehouseId) { this.warehouseId = warehouseId; }
    public Long getSkuId() { return skuId; }
    public void setSkuId(Long skuId) { this.skuId = skuId; }
    public BigDecimal getOnHandQty() { return onHandQty; }
    public void setOnHandQty(BigDecimal onHandQty) { this.onHandQty = onHandQty; }
    public BigDecimal getTotalCost() { return totalCost; }
    public void setTotalCost(BigDecimal totalCost) { this.totalCost = totalCost; }
    public BigDecimal getAvgUnitCost() { return avgUnitCost; }
    public void setAvgUnitCost(BigDecimal avgUnitCost) { this.avgUnitCost = avgUnitCost; }
    public BigDecimal getInTransitQty() { return inTransitQty; }
    public void setInTransitQty(BigDecimal inTransitQty) { this.inTransitQty = inTransitQty; }
    public BigDecimal getReservedQty() { return reservedQty; }
    public void setReservedQty(BigDecimal reservedQty) { this.reservedQty = reservedQty; }
    public BigDecimal getLastInUnitCost() { return lastInUnitCost; }
    public void setLastInUnitCost(BigDecimal lastInUnitCost) { this.lastInUnitCost = lastInUnitCost; }
    public Boolean getCostAbnormalFlag() { return costAbnormalFlag; }
    public void setCostAbnormalFlag(Boolean costAbnormalFlag) { this.costAbnormalFlag = costAbnormalFlag; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
