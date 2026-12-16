package com.shengyitong.erp.inventory.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@TableName("inv_stock_ledger")
public class InvStockLedger {
    @TableId
    private Long id;
    private Long tenantId;
    private Long bookId;
    private LocalDate bizDate;
    private String docType;
    private Long docId;
    private String docNo;
    private Long docLineId;
    private Long warehouseId;
    private Long skuId;
    private String direction;
    private BigDecimal qtyDelta;
    private BigDecimal unitCost;
    private BigDecimal costDelta;
    private BigDecimal afterQty;
    private BigDecimal afterTotalCost;
    private BigDecimal afterAvgCost;
    private Long createdBy;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getBookId() { return bookId; }
    public void setBookId(Long bookId) { this.bookId = bookId; }
    public LocalDate getBizDate() { return bizDate; }
    public void setBizDate(LocalDate bizDate) { this.bizDate = bizDate; }
    public String getDocType() { return docType; }
    public void setDocType(String docType) { this.docType = docType; }
    public Long getDocId() { return docId; }
    public void setDocId(Long docId) { this.docId = docId; }
    public String getDocNo() { return docNo; }
    public void setDocNo(String docNo) { this.docNo = docNo; }
    public Long getDocLineId() { return docLineId; }
    public void setDocLineId(Long docLineId) { this.docLineId = docLineId; }
    public Long getWarehouseId() { return warehouseId; }
    public void setWarehouseId(Long warehouseId) { this.warehouseId = warehouseId; }
    public Long getSkuId() { return skuId; }
    public void setSkuId(Long skuId) { this.skuId = skuId; }
    public String getDirection() { return direction; }
    public void setDirection(String direction) { this.direction = direction; }
    public BigDecimal getQtyDelta() { return qtyDelta; }
    public void setQtyDelta(BigDecimal qtyDelta) { this.qtyDelta = qtyDelta; }
    public BigDecimal getUnitCost() { return unitCost; }
    public void setUnitCost(BigDecimal unitCost) { this.unitCost = unitCost; }
    public BigDecimal getCostDelta() { return costDelta; }
    public void setCostDelta(BigDecimal costDelta) { this.costDelta = costDelta; }
    public BigDecimal getAfterQty() { return afterQty; }
    public void setAfterQty(BigDecimal afterQty) { this.afterQty = afterQty; }
    public BigDecimal getAfterTotalCost() { return afterTotalCost; }
    public void setAfterTotalCost(BigDecimal afterTotalCost) { this.afterTotalCost = afterTotalCost; }
    public BigDecimal getAfterAvgCost() { return afterAvgCost; }
    public void setAfterAvgCost(BigDecimal afterAvgCost) { this.afterAvgCost = afterAvgCost; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
