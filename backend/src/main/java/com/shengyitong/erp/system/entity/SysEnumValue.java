package com.shengyitong.erp.system.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.time.LocalDateTime;

@TableName("sys_enum_value")
public class SysEnumValue {
    @TableId
    private Long id;
    private Long tenantId;
    private Long bookId;
    private String typeCode;
    private String itemCode;
    private String itemName;
    private Integer sortOrder;
    private Boolean isPreset;
    private String status;
    @Version
    private Integer version;
    private Long updatedBy;
    private LocalDateTime updatedAt;
    /** 单据类型才回填：蓝单 / 红单。不落库。 */
    @TableField(exist = false)
    private String directionLabel;
    /** 这项枚举实际挂住的单据或档案。不落库。 */
    @TableField(exist = false)
    private String usageNote;
    /** 停用后是否会拦住对应单据的新建和过账。不落库。 */
    @TableField(exist = false)
    private Boolean postingGate;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getBookId() { return bookId; }
    public void setBookId(Long bookId) { this.bookId = bookId; }
    public String getTypeCode() { return typeCode; }
    public void setTypeCode(String typeCode) { this.typeCode = typeCode; }
    public String getItemCode() { return itemCode; }
    public void setItemCode(String itemCode) { this.itemCode = itemCode; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public Boolean getIsPreset() { return isPreset; }
    public void setIsPreset(Boolean isPreset) { this.isPreset = isPreset; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public String getDirectionLabel() { return directionLabel; }
    public void setDirectionLabel(String directionLabel) { this.directionLabel = directionLabel; }
    public String getUsageNote() { return usageNote; }
    public void setUsageNote(String usageNote) { this.usageNote = usageNote; }
    public Boolean getPostingGate() { return postingGate; }
    public void setPostingGate(Boolean postingGate) { this.postingGate = postingGate; }
}
