package com.shengyitong.erp.finance.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName("fin_partner_balance")
public class FinPartnerBalance {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long bookId;
    private Long partnerId;
    private BigDecimal arBalance;
    private BigDecimal preArBalance;
    private BigDecimal apBalance;
    private BigDecimal preApBalance;
    @Version
    private Integer version;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getBookId() { return bookId; }
    public void setBookId(Long bookId) { this.bookId = bookId; }
    public Long getPartnerId() { return partnerId; }
    public void setPartnerId(Long partnerId) { this.partnerId = partnerId; }
    public BigDecimal getArBalance() { return arBalance; }
    public void setArBalance(BigDecimal arBalance) { this.arBalance = arBalance; }
    public BigDecimal getPreArBalance() { return preArBalance; }
    public void setPreArBalance(BigDecimal preArBalance) { this.preArBalance = preArBalance; }
    public BigDecimal getApBalance() { return apBalance; }
    public void setApBalance(BigDecimal apBalance) { this.apBalance = apBalance; }
    public BigDecimal getPreApBalance() { return preApBalance; }
    public void setPreApBalance(BigDecimal preApBalance) { this.preApBalance = preApBalance; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
