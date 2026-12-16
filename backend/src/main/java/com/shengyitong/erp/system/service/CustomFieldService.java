package com.shengyitong.erp.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.shengyitong.erp.common.api.BizException;
import com.shengyitong.erp.common.api.ErrorCode;
import com.shengyitong.erp.common.audit.AuditLogService;
import com.shengyitong.erp.common.context.TenantContext;
import com.shengyitong.erp.common.context.TenantContextHolder;
import com.shengyitong.erp.system.entity.SysCustomField;
import com.shengyitong.erp.system.mapper.SysCustomFieldMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

/**
 * 档案自定义项元数据服务（每类档案上限 60 项，支持 TEXT/DECIMAL/DATE/ENUM/BOOLEAN）
 */
@Service
public class CustomFieldService {

    public static final int MAX_PER_ENTITY = 60;

    public static final List<Map<String, Object>> ENTITY_CATALOG = List.of(
            Map.of("entityType", "SKU", "label", "商品", "desc", "商品档案新增/编辑表单与列表自定义属性（如产地、保质期、材质等）"),
            Map.of("entityType", "CUSTOMER", "label", "客户", "desc", "客户档案自定义扩展属性（如门店面积、账期备注、客户来源等）"),
            Map.of("entityType", "SUPPLIER", "label", "供应商", "desc", "供应商档案自定义扩展属性（如结算周期、资质有效期、发货地等）"),
            Map.of("entityType", "WAREHOUSE", "label", "仓库", "desc", "仓库档案自定义扩展属性（如温层类型、租赁到期日、面积等）"),
            Map.of("entityType", "EMPLOYEE", "label", "部门员工", "desc", "员工档案自定义扩展属性（如入职日期、紧急联系人、业绩归属等）"),
            Map.of("entityType", "PROJECT", "label", "项目", "desc", "项目档案自定义扩展属性（如项目负责人、预计毛利、工程地址等）")
    );

    private static final Set<String> VALID_ENTITIES = Set.of("SKU", "CUSTOMER", "SUPPLIER", "WAREHOUSE", "EMPLOYEE", "PROJECT");
    private static final Set<String> VALID_TYPES = Set.of("TEXT", "DECIMAL", "DATE", "ENUM", "BOOLEAN");

    private final SysCustomFieldMapper customFieldMapper;
    private final AuditLogService auditLogService;

    public CustomFieldService(SysCustomFieldMapper customFieldMapper, AuditLogService auditLogService) {
        this.customFieldMapper = customFieldMapper;
        this.auditLogService = auditLogService;
    }

    public Map<String, Object> getCatalogWithCounts() {
        TenantContext ctx = TenantContextHolder.require();
        List<SysCustomField> all = customFieldMapper.selectList(new LambdaQueryWrapper<SysCustomField>()
                .eq(SysCustomField::getTenantId, ctx.tenantId())
                .eq(SysCustomField::getBookId, ctx.bookId()));
        Map<String, Long> countMap = new HashMap<>();
        for (SysCustomField f : all) {
            countMap.merge(f.getEntityType(), 1L, Long::sum);
        }
        List<Map<String, Object>> entities = new ArrayList<>();
        for (Map<String, Object> item : ENTITY_CATALOG) {
            Map<String, Object> row = new LinkedHashMap<>(item);
            String type = (String) item.get("entityType");
            row.put("usedCount", countMap.getOrDefault(type, 0L));
            row.put("maxCount", MAX_PER_ENTITY);
            entities.add(row);
        }
        return Map.of("entities", entities, "maxPerEntity", MAX_PER_ENTITY);
    }

    public List<SysCustomField> list(String entityType, boolean onlyEnabled) {
        TenantContext ctx = TenantContextHolder.require();
        LambdaQueryWrapper<SysCustomField> qw = new LambdaQueryWrapper<SysCustomField>()
                .eq(SysCustomField::getTenantId, ctx.tenantId())
                .eq(SysCustomField::getBookId, ctx.bookId())
                .orderByAsc(SysCustomField::getSortOrder)
                .orderByAsc(SysCustomField::getId);
        if (entityType != null && !entityType.isBlank()) {
            qw.eq(SysCustomField::getEntityType, entityType.trim().toUpperCase(Locale.ROOT));
        }
        if (onlyEnabled) {
            qw.eq(SysCustomField::getStatus, "ENABLED");
        }
        return customFieldMapper.selectList(qw);
    }

    @Transactional
    public SysCustomField create(String entityType, String fieldKey, String fieldLabel, String dataType,
                                 String enumTypeCode, String defaultValue, Boolean required,
                                 Boolean showInList, Boolean searchable, String placeholder, Integer sortOrder) {
        TenantContext ctx = TenantContextHolder.require();
        String normEntity = entityType == null ? "" : entityType.trim().toUpperCase(Locale.ROOT);
        if (!VALID_ENTITIES.contains(normEntity)) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "不支持的档案类型：" + entityType);
        }
        String normLabel = fieldLabel == null ? "" : fieldLabel.trim();
        if (normLabel.isEmpty()) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "自定义项名称不能为空");
        }
        String normType = dataType == null ? "TEXT" : dataType.trim().toUpperCase(Locale.ROOT);
        if (!VALID_TYPES.contains(normType)) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "不支持的数据类型：" + dataType);
        }
        if ("ENUM".equals(normType) && (enumTypeCode == null || enumTypeCode.isBlank())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "下拉枚举类型必须绑定系统枚举档案");
        }

        long count = customFieldMapper.selectCount(new LambdaQueryWrapper<SysCustomField>()
                .eq(SysCustomField::getTenantId, ctx.tenantId())
                .eq(SysCustomField::getBookId, ctx.bookId())
                .eq(SysCustomField::getEntityType, normEntity));
        if (count >= MAX_PER_ENTITY) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "单类档案自定义项最多支持 " + MAX_PER_ENTITY + " 个");
        }

        String normKey = normalizeKey(fieldKey);
        long dup = customFieldMapper.selectCount(new LambdaQueryWrapper<SysCustomField>()
                .eq(SysCustomField::getTenantId, ctx.tenantId())
                .eq(SysCustomField::getBookId, ctx.bookId())
                .eq(SysCustomField::getEntityType, normEntity)
                .eq(SysCustomField::getFieldKey, normKey));
        if (dup > 0) {
            throw new BizException(ErrorCode.ERR_UNIQUE_CONFLICT, "字段编码 [" + normKey + "] 在当前档案下已存在");
        }

        Instant now = Instant.now();
        SysCustomField cf = new SysCustomField();
        cf.setId(IdWorker.getId());
        cf.setTenantId(ctx.tenantId());
        cf.setBookId(ctx.bookId());
        cf.setEntityType(normEntity);
        cf.setFieldKey(normKey);
        cf.setFieldLabel(normLabel);
        cf.setDataType(normType);
        cf.setEnumTypeCode("ENUM".equals(normType) ? enumTypeCode.trim() : null);
        cf.setDefaultValue(defaultValue == null || defaultValue.isBlank() ? null : defaultValue.trim());
        cf.setRequired(Boolean.TRUE.equals(required));
        cf.setShowInList(showInList == null || showInList);
        cf.setSearchable(Boolean.TRUE.equals(searchable));
        cf.setPlaceholder(placeholder == null || placeholder.isBlank() ? null : placeholder.trim());
        cf.setIsUsed(false);
        cf.setStatus("ENABLED");
        cf.setSortOrder(sortOrder != null ? sortOrder : (int) (count + 1) * 10);
        cf.setVersion(0);
        cf.setCreatedBy(ctx.userId());
        cf.setCreatedAt(now);
        cf.setUpdatedBy(ctx.userId());
        cf.setUpdatedAt(now);
        customFieldMapper.insert(cf);

        auditLogService.append("SYSTEM_CUSTOM_FIELD", "CREATE", "SYS_CUSTOM_FIELD", cf.getId(),
                normEntity + ":" + normKey, null, cf);
        return cf;
    }

    @Transactional
    public SysCustomField update(Long id, String fieldLabel, String dataType, String enumTypeCode,
                                 String defaultValue, Boolean required, Boolean showInList,
                                 Boolean searchable, String placeholder, String status, Integer sortOrder) {
        TenantContext ctx = TenantContextHolder.require();
        SysCustomField cf = customFieldMapper.selectOne(new LambdaQueryWrapper<SysCustomField>()
                .eq(SysCustomField::getTenantId, ctx.tenantId())
                .eq(SysCustomField::getBookId, ctx.bookId())
                .eq(SysCustomField::getId, id));
        if (cf == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "档案自定义项不存在");
        }
        if (fieldLabel != null && !fieldLabel.isBlank()) {
            cf.setFieldLabel(fieldLabel.trim());
        }
        if (dataType != null && !dataType.isBlank()) {
            String normType = dataType.trim().toUpperCase(Locale.ROOT);
            if (!VALID_TYPES.contains(normType)) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, "不支持的数据类型：" + dataType);
            }
            if (Boolean.TRUE.equals(cf.getIsUsed()) && !normType.equals(cf.getDataType())) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, "该自定义项已有历史数据，禁止变更数据类型");
            }
            cf.setDataType(normType);
        }
        if ("ENUM".equals(cf.getDataType())) {
            if (enumTypeCode != null && !enumTypeCode.isBlank()) {
                cf.setEnumTypeCode(enumTypeCode.trim());
            } else if (cf.getEnumTypeCode() == null || cf.getEnumTypeCode().isBlank()) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, "下拉枚举类型必须绑定系统枚举档案");
            }
        } else {
            cf.setEnumTypeCode(null);
        }
        if (defaultValue != null) {
            cf.setDefaultValue(defaultValue.isBlank() ? null : defaultValue.trim());
        }
        if (required != null) cf.setRequired(required);
        if (showInList != null) cf.setShowInList(showInList);
        if (searchable != null) cf.setSearchable(searchable);
        if (placeholder != null) cf.setPlaceholder(placeholder.isBlank() ? null : placeholder.trim());
        if (status != null && ("ENABLED".equals(status) || "DISABLED".equals(status))) {
            cf.setStatus(status);
        }
        if (sortOrder != null) cf.setSortOrder(sortOrder);
        cf.setVersion((cf.getVersion() == null ? 0 : cf.getVersion()) + 1);
        cf.setUpdatedBy(ctx.userId());
        cf.setUpdatedAt(Instant.now());
        customFieldMapper.updateById(cf);

        auditLogService.append("SYSTEM_CUSTOM_FIELD", "UPDATE", "SYS_CUSTOM_FIELD", cf.getId(),
                cf.getEntityType() + ":" + cf.getFieldKey(), null, cf);
        return cf;
    }

    @Transactional
    public void delete(Long id) {
        TenantContext ctx = TenantContextHolder.require();
        SysCustomField cf = customFieldMapper.selectOne(new LambdaQueryWrapper<SysCustomField>()
                .eq(SysCustomField::getTenantId, ctx.tenantId())
                .eq(SysCustomField::getBookId, ctx.bookId())
                .eq(SysCustomField::getId, id));
        if (cf == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "档案自定义项不存在");
        }
        if (Boolean.TRUE.equals(cf.getIsUsed())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "该自定义项已被业务数据引用，请改为【停用】而非删除");
        }
        customFieldMapper.deleteById(id);
        auditLogService.append("SYSTEM_CUSTOM_FIELD", "DELETE", "SYS_CUSTOM_FIELD", cf.getId(),
                cf.getEntityType() + ":" + cf.getFieldKey(), cf, null);
    }

    private String normalizeKey(String raw) {
        if (raw == null || raw.isBlank()) {
            return "cf_" + (System.currentTimeMillis() % 1000000);
        }
        String cleaned = raw.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
        if (cleaned.isEmpty() || !Character.isLetter(cleaned.charAt(0))) {
            cleaned = "cf_" + cleaned;
        }
        return cleaned.length() > 48 ? cleaned.substring(0, 48) : cleaned;
    }
}
