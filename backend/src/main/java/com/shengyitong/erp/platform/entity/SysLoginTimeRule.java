package com.shengyitong.erp.platform.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.time.LocalDateTime;

@TableName("sys_login_time_rule")
public class SysLoginTimeRule {
    @TableId
    private Long id;
    private Long tenantId;
    private Boolean enabled;
    private String weekdaysMask;
    private String startTime;
    private String endTime;
    private String applyMode;
    private String memberIdsJson;
    private Integer sessionTimeoutMin;
    @Version
    private Integer version;
    private Long updatedBy;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
    public String getWeekdaysMask() { return weekdaysMask; }
    public void setWeekdaysMask(String weekdaysMask) { this.weekdaysMask = weekdaysMask; }
    public String getStartTime() { return startTime; }
    public void setStartTime(String startTime) { this.startTime = startTime; }
    public String getEndTime() { return endTime; }
    public void setEndTime(String endTime) { this.endTime = endTime; }
    public String getApplyMode() { return applyMode; }
    public void setApplyMode(String applyMode) { this.applyMode = applyMode; }
    public String getMemberIdsJson() { return memberIdsJson; }
    public void setMemberIdsJson(String memberIdsJson) { this.memberIdsJson = memberIdsJson; }
    public Integer getSessionTimeoutMin() { return sessionTimeoutMin; }
    public void setSessionTimeoutMin(Integer sessionTimeoutMin) { this.sessionTimeoutMin = sessionTimeoutMin; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
