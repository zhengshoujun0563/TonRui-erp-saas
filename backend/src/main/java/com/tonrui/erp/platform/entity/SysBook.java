package com.tonrui.erp.platform.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.time.LocalDate;
import java.time.LocalDateTime;

@TableName("sys_book")
public class SysBook {
    @TableId
    private Long id;
    private Long tenantId;
    private String bookCode;
    private String bookName;
    private String initStatus;
    private LocalDate initCutoffDate;
    private LocalDate bookStartDate;
    private LocalDate lockedUntilDate;
    private String currencyCode;
    @Version
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public String getBookCode() { return bookCode; }
    public void setBookCode(String bookCode) { this.bookCode = bookCode; }
    public String getBookName() { return bookName; }
    public void setBookName(String bookName) { this.bookName = bookName; }
    public String getInitStatus() { return initStatus; }
    public void setInitStatus(String initStatus) { this.initStatus = initStatus; }
    public LocalDate getInitCutoffDate() { return initCutoffDate; }
    public void setInitCutoffDate(LocalDate initCutoffDate) { this.initCutoffDate = initCutoffDate; }
    public LocalDate getBookStartDate() { return bookStartDate; }
    public void setBookStartDate(LocalDate bookStartDate) { this.bookStartDate = bookStartDate; }
    public LocalDate getLockedUntilDate() { return lockedUntilDate; }
    public void setLockedUntilDate(LocalDate lockedUntilDate) { this.lockedUntilDate = lockedUntilDate; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
