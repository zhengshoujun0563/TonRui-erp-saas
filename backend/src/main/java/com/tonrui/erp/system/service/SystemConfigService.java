package com.tonrui.erp.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tonrui.erp.common.api.BizException;
import com.tonrui.erp.common.api.ErrorCode;
import com.tonrui.erp.common.api.PageResult;
import com.tonrui.erp.common.audit.AuditLogService;
import com.tonrui.erp.common.audit.SysAuditLog;
import com.tonrui.erp.common.audit.SysAuditLogMapper;
import com.tonrui.erp.common.config.TenantBootstrapHook;
import com.tonrui.erp.common.context.TenantContext;
import com.tonrui.erp.common.context.TenantContextHolder;
import com.tonrui.erp.platform.entity.SysBook;
import com.tonrui.erp.platform.service.TenantAdminService;
import com.tonrui.erp.system.entity.SysAuditSetting;
import com.tonrui.erp.system.entity.SysBookOption;
import com.tonrui.erp.system.entity.SysCodeRule;
import com.tonrui.erp.system.entity.SysDocTemplate;
import com.tonrui.erp.system.entity.SysDocTemplateField;
import com.tonrui.erp.system.entity.SysEnumType;
import com.tonrui.erp.system.entity.SysEnumValue;
import com.tonrui.erp.system.mapper.SysAuditSettingMapper;
import com.tonrui.erp.system.mapper.SysBookOptionMapper;
import com.tonrui.erp.system.mapper.SysCodeRuleMapper;
import com.tonrui.erp.system.mapper.SysDocTemplateFieldMapper;
import com.tonrui.erp.system.mapper.SysDocTemplateMapper;
import com.tonrui.erp.system.mapper.SysEnumTypeMapper;
import com.tonrui.erp.system.mapper.SysEnumValueMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 账套内系统配置引擎（L3：选项 / 审核 / 单据模板 / 编码规则 / 枚举字典 / 操作日志）。
 */
@Service
public class SystemConfigService implements TenantBootstrapHook {

    private final SysBookOptionMapper optionMapper;
    private final SysAuditSettingMapper auditSettingMapper;
    private final SysDocTemplateMapper templateMapper;
    private final SysDocTemplateFieldMapper templateFieldMapper;
    private final SysCodeRuleMapper codeRuleMapper;
    private final SysEnumTypeMapper enumTypeMapper;
    private final SysEnumValueMapper enumValueMapper;
    private final SysAuditLogMapper auditLogMapper;
    private final TenantAdminService tenantAdminService;
    private final CodeGeneratorService codeGeneratorService;
    private final AuditLogService auditLogService;
    private final List<PendingAuditChecker> pendingAuditCheckers;

    public SystemConfigService(SysBookOptionMapper optionMapper,
                               SysAuditSettingMapper auditSettingMapper,
                               SysDocTemplateMapper templateMapper,
                               SysDocTemplateFieldMapper templateFieldMapper,
                               SysCodeRuleMapper codeRuleMapper,
                               SysEnumTypeMapper enumTypeMapper,
                               SysEnumValueMapper enumValueMapper,
                               SysAuditLogMapper auditLogMapper,
                               TenantAdminService tenantAdminService,
                               CodeGeneratorService codeGeneratorService,
                               AuditLogService auditLogService,
                               List<PendingAuditChecker> pendingAuditCheckers) {
        this.optionMapper = optionMapper;
        this.auditSettingMapper = auditSettingMapper;
        this.templateMapper = templateMapper;
        this.templateFieldMapper = templateFieldMapper;
        this.codeRuleMapper = codeRuleMapper;
        this.enumTypeMapper = enumTypeMapper;
        this.enumValueMapper = enumValueMapper;
        this.auditLogMapper = auditLogMapper;
        this.tenantAdminService = tenantAdminService;
        this.codeGeneratorService = codeGeneratorService;
        this.auditLogService = auditLogService;
        this.pendingAuditCheckers = pendingAuditCheckers;
    }

    @Override
    public void onTenantBookCreated(Long tenantId, Long bookId, Long ownerMemberId, String tenantName) {
        seedBookDefaults(tenantId, bookId, false);
    }

    public void seedBookDefaults(Long tenantId, Long bookId, boolean bookAlreadyEnabled) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        seedOptions(tenantId, bookId, bookAlreadyEnabled, now);
        seedAuditSettings(tenantId, bookId, now);
        seedCodeRules(tenantId, bookId, now);
        seedEnums(tenantId, bookId, now);
        seedTemplates(tenantId, bookId, now);
    }

    private void seedOptions(Long tenantId, Long bookId, boolean bookEnabled, LocalDateTime now) {
        record OptDef(String group, String key, String val, String trigger) {}
        List<OptDef> defs = List.of(
                new OptDef("INVENTORY", "costing_method", "MOVING_AVG", "AFTER_INIT"),
                new OptDef("INVENTORY", "costing_dimension", "WAREHOUSE_SKU", "AFTER_INIT"),
                new OptDef("INVENTORY", "allow_negative_stock", "false", "ALWAYS_LOCKED"),
                new OptDef("INVENTORY", "available_qty_control", "WARN", "NONE"),
                new OptDef("INVENTORY", "zero_cost_prompt", "true", "NONE"),
                new OptDef("PURCHASE", "pur_receipt_require_po", "false", "NONE"),
                new OptDef("PURCHASE", "allow_over_receipt", "false", "NONE"),
                new OptDef("PURCHASE", "pur_return_require_source", "true", "NONE"),
                new OptDef("PURCHASE", "zero_price_control", "true", "NONE"),
                new OptDef("SALES", "sale_quote_tax_included", "true", "NONE"),
                new OptDef("SALES", "handle_tax", "true", "AFTER_INIT"),
                new OptDef("SALES", "allow_over_delivery", "false", "NONE"),
                new OptDef("SALES", "below_cost_control", "WARN", "NONE"),
                new OptDef("SALES", "sal_return_require_source", "true", "NONE"),
                new OptDef("FINANCE", "writeoff_mode", "BY_DOCUMENT", "NONE"),
                new OptDef("FINANCE", "modify_after_writeoff", "false", "NONE"),
                new OptDef("GENERAL", "qty_decimal_scale", "4", "NONE"),
                new OptDef("GENERAL", "price_decimal_scale", "6", "NONE"),
                new OptDef("GENERAL", "amount_decimal_scale", "2", "ALWAYS_LOCKED"),
                new OptDef("GENERAL", "partial_detail_perm_mode", "DENY_ALL", "NONE"),
                new OptDef("GENERAL", "allow_duplicate_partner_name", "false", "NONE"),
                new OptDef("MARKETING", "new_sku_days", "15", "NONE"),
                new OptDef("MARKETING", "slow_moving_days", "90", "NONE"),
                new OptDef("SECURITY", "mask_sensitive_fields", "true", "NONE")
        );
        for (OptDef def : defs) {
            Long cnt = optionMapper.selectCount(new LambdaQueryWrapper<SysBookOption>()
                    .eq(SysBookOption::getTenantId, tenantId)
                    .eq(SysBookOption::getBookId, bookId)
                    .eq(SysBookOption::getOptionKey, def.key()));
            if (cnt != null && cnt > 0) continue;
            SysBookOption opt = new SysBookOption();
            opt.setTenantId(tenantId);
            opt.setBookId(bookId);
            opt.setOptionGroup(def.group());
            opt.setOptionKey(def.key());
            opt.setOptionValue(def.val());
            opt.setFreezeTrigger(def.trigger());
            boolean frozen = "ALWAYS_LOCKED".equals(def.trigger()) || (bookEnabled && "AFTER_INIT".equals(def.trigger()));
            opt.setIsFrozen(frozen);
            opt.setVersion(0);
            opt.setUpdatedAt(now);
            optionMapper.insert(opt);
        }
    }

    private void seedAuditSettings(Long tenantId, Long bookId, LocalDateTime now) {
        List<String[]> defs = List.of(
                new String[]{"PURCHASE", "PO", "0"},
                new String[]{"PURCHASE", "PUR_RECEIPT", "1"},
                new String[]{"PURCHASE", "PUR_RETURN", "1"},
                new String[]{"SALES", "SO", "0"},
                new String[]{"SALES", "SAL_DELIVERY", "1"},
                new String[]{"SALES", "SAL_RETURN", "1"},
                new String[]{"INVENTORY", "INV_OTHER_IN", "0"},
                new String[]{"INVENTORY", "INV_OTHER_OUT", "1"},
                new String[]{"INVENTORY", "INV_TRANSFER", "1"},
                new String[]{"INVENTORY", "INV_STOCKTAKE", "1"},
                new String[]{"INVENTORY", "INV_COST_ADJ", "1"},
                new String[]{"FINANCE", "FIN_RECEIPT", "1"},
                new String[]{"FINANCE", "FIN_PAYMENT", "1"}
        );
        for (String[] d : defs) {
            Long cnt = auditSettingMapper.selectCount(new LambdaQueryWrapper<SysAuditSetting>()
                    .eq(SysAuditSetting::getTenantId, tenantId)
                    .eq(SysAuditSetting::getBookId, bookId)
                    .eq(SysAuditSetting::getDocType, d[1]));
            if (cnt != null && cnt > 0) continue;
            SysAuditSetting s = new SysAuditSetting();
            s.setTenantId(tenantId);
            s.setBookId(bookId);
            s.setModuleCode(d[0]);
            s.setDocType(d[1]);
            s.setAuditEnabled("1".equals(d[2]));
            s.setIsSystemLocked(false);
            s.setVersion(0);
            s.setUpdatedAt(now);
            auditSettingMapper.insert(s);
        }
    }

    private void seedCodeRules(Long tenantId, Long bookId, LocalDateTime now) {
        record RuleDef(String cat, String type, String p1, String p2Type, String p2Val, int len, String cycle, String sep) {}
        List<RuleDef> defs = List.of(
                new RuleDef("DOCUMENT", "INV_OTHER_IN", "OIN", "DATE", "YYYYMMDD", 4, "DAY", "-"),
                new RuleDef("DOCUMENT", "PUR_RECEIPT", "PS", "DATE", "YYYYMMDD", 4, "DAY", "-"),
                new RuleDef("DOCUMENT", "SAL_DELIVERY", "SA", "DATE", "YYYYMMDD", 4, "DAY", "-"),
                new RuleDef("DOCUMENT", "FIN_RECEIPT", "SK", "DATE", "YYYYMMDD", 4, "DAY", "-"),
                new RuleDef("DOCUMENT", "FIN_PAYMENT", "FK", "DATE", "YYYYMMDD", 4, "DAY", "-"),
                new RuleDef("MASTER", "SKU", "SKU", "EMPTY", null, 5, "NEVER", "-"),
                new RuleDef("MASTER", "PARTNER", "WL", "EMPTY", null, 4, "NEVER", "-"),
                new RuleDef("MASTER", "WAREHOUSE", "WH", "EMPTY", null, 3, "NEVER", "-"),
                new RuleDef("MASTER", "ACCOUNT", "ACC", "EMPTY", null, 3, "NEVER", "-"),
                new RuleDef("MASTER", "EMPLOYEE", "EMP", "EMPTY", null, 4, "NEVER", "-")
        );
        for (RuleDef d : defs) {
            Long cnt = codeRuleMapper.selectCount(new LambdaQueryWrapper<SysCodeRule>()
                    .eq(SysCodeRule::getTenantId, tenantId)
                    .eq(SysCodeRule::getBookId, bookId)
                    .eq(SysCodeRule::getTargetCategory, d.cat())
                    .eq(SysCodeRule::getTargetType, d.type()));
            if (cnt != null && cnt > 0) continue;
            SysCodeRule r = new SysCodeRule();
            r.setTenantId(tenantId);
            r.setBookId(bookId);
            r.setTargetCategory(d.cat());
            r.setTargetType(d.type());
            r.setCodingMode("AUTO");
            r.setPrefix1Type("FIXED");
            r.setPrefix1Val(d.p1());
            r.setPrefix2Type(d.p2Type());
            r.setPrefix2Val(d.p2Val());
            r.setPrefix3Type("EMPTY");
            r.setSeqLength(d.len());
            r.setSeqStart(1);
            r.setResetCycle(d.cycle());
            r.setSepChar(d.sep());
            r.setAutoFillGap(false);
            r.setVersion(0);
            r.setUpdatedAt(now);
            codeRuleMapper.insert(r);
        }
    }

    private void seedEnums(Long tenantId, Long bookId, LocalDateTime now) {
        Map<String, String> types = new LinkedHashMap<>();
        types.put("OTHER_IN_REASON", "其他入库原因");
        types.put("OTHER_OUT_REASON", "其他出库原因");
        types.put("PAYMENT_TERM", "收付款条件");
        types.put("CUSTOMER_LEVEL", "客户等级");

        Map<String, List<String[]>> values = Map.of(
                "OTHER_IN_REASON", List.of(new String[]{"GIFT_IN", "获赠入库"}, new String[]{"GAIN_IN", "盘盈补录"}, new String[]{"OTHER_IN", "其他调整入库"}),
                "OTHER_OUT_REASON", List.of(new String[]{"DAMAGE_OUT", "报损出库"}, new String[]{"SAMPLE_OUT", "样品领用"}, new String[]{"LOSS_OUT", "盘亏出库"}),
                "PAYMENT_TERM", List.of(new String[]{"CASH", "现结"}, new String[]{"MONTHLY_30", "月结30天"}, new String[]{"PREPAY", "先款后货"}),
                "CUSTOMER_LEVEL", List.of(new String[]{"VIP", "核心大客户"}, new String[]{"WHOLESALE", "批发客户"}, new String[]{"RETAIL", "零售散客"})
        );

        for (Map.Entry<String, String> e : types.entrySet()) {
            Long cnt = enumTypeMapper.selectCount(new LambdaQueryWrapper<SysEnumType>()
                    .eq(SysEnumType::getTenantId, tenantId)
                    .eq(SysEnumType::getBookId, bookId)
                    .eq(SysEnumType::getTypeCode, e.getKey()));
            if (cnt == null || cnt == 0) {
                SysEnumType t = new SysEnumType();
                t.setTenantId(tenantId);
                t.setBookId(bookId);
                t.setTypeCode(e.getKey());
                t.setTypeName(e.getValue());
                t.setIsPreset(true);
                t.setCreatedAt(now);
                enumTypeMapper.insert(t);
            }
            int order = 1;
            for (String[] pair : values.getOrDefault(e.getKey(), List.of())) {
                Long vcnt = enumValueMapper.selectCount(new LambdaQueryWrapper<SysEnumValue>()
                        .eq(SysEnumValue::getTenantId, tenantId)
                        .eq(SysEnumValue::getBookId, bookId)
                        .eq(SysEnumValue::getTypeCode, e.getKey())
                        .eq(SysEnumValue::getItemCode, pair[0]));
                if (vcnt == null || vcnt == 0) {
                    SysEnumValue v = new SysEnumValue();
                    v.setTenantId(tenantId);
                    v.setBookId(bookId);
                    v.setTypeCode(e.getKey());
                    v.setItemCode(pair[0]);
                    v.setItemName(pair[1]);
                    v.setSortOrder(order++);
                    v.setIsPreset(true);
                    v.setStatus("ENABLED");
                    v.setVersion(0);
                    v.setUpdatedAt(now);
                    enumValueMapper.insert(v);
                }
            }
        }
    }

    private void seedTemplates(Long tenantId, Long bookId, LocalDateTime now) {
        String docType = "INV_OTHER_IN";
        Long cnt = templateMapper.selectCount(new LambdaQueryWrapper<SysDocTemplate>()
                .eq(SysDocTemplate::getTenantId, tenantId)
                .eq(SysDocTemplate::getBookId, bookId)
                .eq(SysDocTemplate::getDocType, docType));
        if (cnt != null && cnt > 0) return;

        SysDocTemplate tpl = new SysDocTemplate();
        tpl.setTenantId(tenantId);
        tpl.setBookId(bookId);
        tpl.setDocType(docType);
        tpl.setTemplateVersion(1);
        tpl.setIsActive(true);
        tpl.setCreatedAt(now);
        templateMapper.insert(tpl);

        record FDef(String sec, String key, String label, String dataType, String enumCode, boolean core, boolean sysRo, boolean req, Integer width, boolean sum) {}
        List<FDef> fields = List.of(
                new FDef("HEADER", "docNo", "单据编号", "TEXT", null, true, true, true, null, false),
                new FDef("HEADER", "bizDate", "业务日期", "DATE", null, true, false, true, null, false),
                new FDef("HEADER", "warehouseId", "入库仓库", "REF", null, true, false, true, null, false),
                new FDef("HEADER", "reasonEnumCode", "入库原因", "ENUM", "OTHER_IN_REASON", false, false, false, null, false),
                new FDef("HEADER", "remark", "单据备注", "TEXT", null, false, false, false, null, false),
                new FDef("BODY", "skuId", "商品", "REF", null, true, false, true, 240, false),
                new FDef("BODY", "qty", "入库数量", "DECIMAL", null, true, false, true, 130, true),
                new FDef("BODY", "unitCost", "单位成本", "DECIMAL", null, true, false, true, 140, false),
                new FDef("BODY", "amount", "行金额", "DECIMAL", null, true, true, false, 140, true),
                new FDef("BODY", "remark", "行备注", "TEXT", null, false, false, false, 160, false)
        );
        int sort = 1;
        for (FDef f : fields) {
            SysDocTemplateField tf = new SysDocTemplateField();
            tf.setTenantId(tenantId);
            tf.setBookId(bookId);
            tf.setTemplateId(tpl.getId());
            tf.setSection(f.sec());
            tf.setFieldKey(f.key());
            tf.setBaseLabel(f.label());
            tf.setDisplayName(f.label());
            tf.setPrintName(f.label());
            tf.setDataType(f.dataType());
            tf.setEnumTypeCode(f.enumCode());
            tf.setIsCustom(false);
            tf.setIsCore(f.core());
            tf.setIsSystemReadonly(f.sysRo());
            tf.setVisible(true);
            tf.setRequired(f.req());
            tf.setReadonly(f.sysRo());
            tf.setColWidth(f.width());
            tf.setShowSum(f.sum());
            tf.setSortOrder(sort++);
            templateFieldMapper.insert(tf);
        }
    }

    // ---------- 选项设置 SYS-01 ----------
    public List<SysBookOption> listOptions(String group) {
        TenantContext ctx = TenantContextHolder.require();
        LambdaQueryWrapper<SysBookOption> qw = new LambdaQueryWrapper<SysBookOption>()
                .eq(SysBookOption::getBookId, ctx.bookId())
                .orderByAsc(SysBookOption::getOptionGroup)
                .orderByAsc(SysBookOption::getId);
        if (group != null && !group.isBlank()) {
            qw.eq(SysBookOption::getOptionGroup, group.toUpperCase());
        }
        return optionMapper.selectList(qw);
    }

    @Transactional
    public List<SysBookOption> updateOptions(Map<String, String> updates) {
        TenantContext ctx = TenantContextHolder.require();
        SysBook book = tenantAdminService.getCurrentBook();
        boolean bookEnabled = "ENABLED".equals(book.getInitStatus());
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        List<SysBookOption> changed = new ArrayList<>();
        for (Map.Entry<String, String> entry : updates.entrySet()) {
            SysBookOption opt = optionMapper.selectOne(new LambdaQueryWrapper<SysBookOption>()
                    .eq(SysBookOption::getBookId, ctx.bookId())
                    .eq(SysBookOption::getOptionKey, entry.getKey()));
            if (opt == null) {
                throw new BizException(ErrorCode.ERR_NOT_FOUND, "未知系统选项：" + entry.getKey());
            }
            if (opt.getOptionValue().equals(entry.getValue())) {
                continue;
            }
            boolean locked = Boolean.TRUE.equals(opt.getIsFrozen())
                    || "ALWAYS_LOCKED".equals(opt.getFreezeTrigger())
                    || (bookEnabled && "AFTER_INIT".equals(opt.getFreezeTrigger()));
            if (locked) {
                throw new BizException(ErrorCode.ERR_OPTION_LOCKED_AFTER_INIT,
                        "选项 " + opt.getOptionKey() + " 在账套启用后已冻结，禁止修改");
            }
            String oldVal = opt.getOptionValue();
            opt.setOptionValue(entry.getValue());
            opt.setUpdatedBy(ctx.memberId());
            opt.setUpdatedAt(now);
            optionMapper.updateById(opt);
            changed.add(opt);
            auditLogService.append("SYSTEM", "OPTION_UPDATE", "OPTION", opt.getId(), opt.getOptionKey(),
                    Map.of("value", oldVal), Map.of("value", entry.getValue()));
        }
        return listOptions(null);
    }

    @Transactional
    public void freezeAfterInitOptions() {
        TenantContext ctx = TenantContextHolder.require();
        List<SysBookOption> list = optionMapper.selectList(new LambdaQueryWrapper<SysBookOption>()
                .eq(SysBookOption::getBookId, ctx.bookId())
                .eq(SysBookOption::getFreezeTrigger, "AFTER_INIT"));
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        for (SysBookOption opt : list) {
            opt.setIsFrozen(true);
            opt.setUpdatedBy(ctx.memberId());
            opt.setUpdatedAt(now);
            optionMapper.updateById(opt);
        }
    }

    // ---------- 审核设置 SYS-02 ----------
    public List<SysAuditSetting> listAuditSettings() {
        TenantContext ctx = TenantContextHolder.require();
        return auditSettingMapper.selectList(new LambdaQueryWrapper<SysAuditSetting>()
                .eq(SysAuditSetting::getBookId, ctx.bookId())
                .orderByAsc(SysAuditSetting::getModuleCode)
                .orderByAsc(SysAuditSetting::getId));
    }

    public boolean isAuditEnabled(String docType) {
        TenantContext ctx = TenantContextHolder.require();
        SysAuditSetting setting = auditSettingMapper.selectOne(new LambdaQueryWrapper<SysAuditSetting>()
                .eq(SysAuditSetting::getBookId, ctx.bookId())
                .eq(SysAuditSetting::getDocType, docType));
        return setting != null && Boolean.TRUE.equals(setting.getAuditEnabled());
    }

    @Transactional
    public List<SysAuditSetting> updateAuditSettings(List<Map<String, Object>> items) {
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        for (Map<String, Object> item : items) {
            String docType = String.valueOf(item.get("docType"));
            boolean targetEnabled = Boolean.TRUE.equals(item.get("auditEnabled"));
            SysAuditSetting setting = auditSettingMapper.selectOne(new LambdaQueryWrapper<SysAuditSetting>()
                    .eq(SysAuditSetting::getBookId, ctx.bookId())
                    .eq(SysAuditSetting::getDocType, docType));
            if (setting == null) {
                throw new BizException(ErrorCode.ERR_NOT_FOUND, "未找到审核配置：" + docType);
            }
            if (Boolean.TRUE.equals(setting.getIsSystemLocked()) && !targetEnabled) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, docType + " 为系统强制审核单据，不可关闭");
            }
            if (Boolean.TRUE.equals(setting.getAuditEnabled()) && !targetEnabled) {
                for (PendingAuditChecker checker : pendingAuditCheckers) {
                    if (checker.supports(docType) && checker.countPendingAudit(ctx.tenantId(), ctx.bookId()) > 0) {
                        throw new BizException(ErrorCode.ERR_PENDING_AUDIT_EXISTS,
                                docType + " 存在待审核单据，请先全部审核或退回草稿后再关闭审核开关");
                    }
                }
            }
            boolean oldVal = Boolean.TRUE.equals(setting.getAuditEnabled());
            if (oldVal != targetEnabled) {
                setting.setAuditEnabled(targetEnabled);
                setting.setUpdatedBy(ctx.memberId());
                setting.setUpdatedAt(now);
                auditSettingMapper.updateById(setting);
                auditLogService.append("SYSTEM", "AUDIT_SETTING_UPDATE", "AUDIT_SETTING", setting.getId(), docType,
                        Map.of("auditEnabled", oldVal), Map.of("auditEnabled", targetEnabled));
            }
        }
        return listAuditSettings();
    }

    // ---------- 单据模板 SYS-10 ----------
    public Map<String, Object> getActiveTemplate(String docType) {
        TenantContext ctx = TenantContextHolder.require();
        SysDocTemplate tpl = templateMapper.selectOne(new LambdaQueryWrapper<SysDocTemplate>()
                .eq(SysDocTemplate::getBookId, ctx.bookId())
                .eq(SysDocTemplate::getDocType, docType)
                .eq(SysDocTemplate::getIsActive, true)
                .orderByDesc(SysDocTemplate::getTemplateVersion)
                .last("LIMIT 1"));
        if (tpl == null) {
            seedTemplates(ctx.tenantId(), ctx.bookId(), LocalDateTime.now(ZoneOffset.UTC));
            tpl = templateMapper.selectOne(new LambdaQueryWrapper<SysDocTemplate>()
                    .eq(SysDocTemplate::getBookId, ctx.bookId())
                    .eq(SysDocTemplate::getDocType, docType)
                    .eq(SysDocTemplate::getIsActive, true)
                    .last("LIMIT 1"));
        }
        if (tpl == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "未配置该单据模板：" + docType);
        }
        List<SysDocTemplateField> fields = templateFieldMapper.selectList(new LambdaQueryWrapper<SysDocTemplateField>()
                .eq(SysDocTemplateField::getBookId, ctx.bookId())
                .eq(SysDocTemplateField::getTemplateId, tpl.getId())
                .orderByAsc(SysDocTemplateField::getSection)
                .orderByAsc(SysDocTemplateField::getSortOrder));
        return Map.of(
                "id", tpl.getId(),
                "docType", tpl.getDocType(),
                "templateVersion", tpl.getTemplateVersion(),
                "fields", fields
        );
    }

    public record TemplateFieldUpdate(
            String section,
            String fieldKey,
            String displayName,
            String printName,
            String defaultValue,
            String dataType,
            Boolean isCustom,
            Boolean visible,
            Boolean required,
            Boolean readonly,
            Integer colWidth,
            Boolean showSum,
            Integer sortOrder
    ) {}

    @Transactional
    public Map<String, Object> saveTemplate(String docType, List<TemplateFieldUpdate> fieldUpdates) {
        TenantContext ctx = TenantContextHolder.require();
        Map<String, Object> active = getActiveTemplate(docType);
        Long oldTplId = (Long) active.get("id");
        int nextVersion = ((Integer) active.get("templateVersion")) + 1;
        @SuppressWarnings("unchecked")
        List<SysDocTemplateField> existingFields = (List<SysDocTemplateField>) active.get("fields");
        Map<String, SysDocTemplateField> existingMap = new LinkedHashMap<>();
        for (SysDocTemplateField f : existingFields) {
            existingMap.put(f.getSection() + ":" + f.getFieldKey(), f);
        }

        // 校验核心字段与自定义字段上限
        long headerCustom = 0;
        long bodyCustom = 0;
        for (TemplateFieldUpdate u : fieldUpdates) {
            String key = u.section() + ":" + u.fieldKey();
            SysDocTemplateField base = existingMap.get(key);
            boolean isCore = base != null && Boolean.TRUE.equals(base.getIsCore());
            boolean isSysRo = base != null && Boolean.TRUE.equals(base.getIsSystemReadonly());
            boolean visible = u.visible() == null || u.visible();
            boolean required = Boolean.TRUE.equals(u.required());
            boolean readonly = Boolean.TRUE.equals(u.readonly());

            if (isCore && !visible) {
                throw new BizException(ErrorCode.ERR_CORE_FIELD_PROTECTED, "核心字段禁止隐藏：" + u.fieldKey());
            }
            if (isCore && !isSysRo && !required) {
                throw new BizException(ErrorCode.ERR_CORE_FIELD_PROTECTED, "核心字段禁止取消必录：" + u.fieldKey());
            }
            if (isSysRo && !readonly) {
                throw new BizException(ErrorCode.ERR_CORE_FIELD_PROTECTED, "系统回写字段强制只读：" + u.fieldKey());
            }
            if (Boolean.TRUE.equals(u.isCustom()) || base == null) {
                if ("HEADER".equals(u.section())) headerCustom++;
                if ("BODY".equals(u.section())) bodyCustom++;
            }
        }
        if (headerCustom > 10 || bodyCustom > 10) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "表头与表体自定义字段各最多 10 个");
        }

        SysDocTemplate oldTpl = templateMapper.selectById(oldTplId);
        oldTpl.setIsActive(false);
        templateMapper.updateById(oldTpl);

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        SysDocTemplate newTpl = new SysDocTemplate();
        newTpl.setTenantId(ctx.tenantId());
        newTpl.setBookId(ctx.bookId());
        newTpl.setDocType(docType);
        newTpl.setTemplateVersion(nextVersion);
        newTpl.setIsActive(true);
        newTpl.setCreatedBy(ctx.memberId());
        newTpl.setCreatedAt(now);
        templateMapper.insert(newTpl);

        int sort = 1;
        for (TemplateFieldUpdate u : fieldUpdates) {
            SysDocTemplateField base = existingMap.get(u.section() + ":" + u.fieldKey());
            boolean visible = u.visible() == null || u.visible();
            boolean required = visible && Boolean.TRUE.equals(u.required());

            SysDocTemplateField tf = new SysDocTemplateField();
            tf.setTenantId(ctx.tenantId());
            tf.setBookId(ctx.bookId());
            tf.setTemplateId(newTpl.getId());
            tf.setSection(u.section());
            tf.setFieldKey(u.fieldKey());
            tf.setBaseLabel(base != null ? base.getBaseLabel() : u.displayName());
            tf.setDisplayName(u.displayName() != null && !u.displayName().isBlank() ? u.displayName().trim() : tf.getBaseLabel());
            tf.setPrintName(u.printName() != null && !u.printName().isBlank() ? u.printName().trim() : tf.getDisplayName());
            tf.setDefaultValue(u.defaultValue());
            tf.setDataType(base != null ? base.getDataType() : (u.dataType() == null ? "TEXT" : u.dataType()));
            tf.setEnumTypeCode(base != null ? base.getEnumTypeCode() : null);
            tf.setIsCustom(base == null || Boolean.TRUE.equals(base.getIsCustom()));
            tf.setIsCore(base != null && Boolean.TRUE.equals(base.getIsCore()));
            tf.setIsSystemReadonly(base != null && Boolean.TRUE.equals(base.getIsSystemReadonly()));
            tf.setVisible(visible);
            tf.setRequired(required);
            tf.setReadonly(Boolean.TRUE.equals(u.readonly()));
            tf.setColWidth(u.colWidth());
            tf.setShowSum(Boolean.TRUE.equals(u.showSum()));
            tf.setSortOrder(u.sortOrder() != null ? u.sortOrder() : sort++);
            templateFieldMapper.insert(tf);
        }

        auditLogService.append("SYSTEM", "DOC_TEMPLATE_UPDATE", "DOC_TEMPLATE", newTpl.getId(), docType,
                Map.of("version", nextVersion - 1), Map.of("version", nextVersion));
        return getActiveTemplate(docType);
    }

    // ---------- 编码规则 SYS-19 / SYS-20 ----------
    public List<Map<String, Object>> listCodeRules() {
        TenantContext ctx = TenantContextHolder.require();
        List<SysCodeRule> rules = codeRuleMapper.selectList(new LambdaQueryWrapper<SysCodeRule>()
                .eq(SysCodeRule::getBookId, ctx.bookId())
                .orderByAsc(SysCodeRule::getTargetCategory)
                .orderByAsc(SysCodeRule::getId));
        return rules.stream().map(r -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", r.getId());
            row.put("targetCategory", r.getTargetCategory());
            row.put("targetType", r.getTargetType());
            row.put("codingMode", r.getCodingMode());
            row.put("prefix1Type", r.getPrefix1Type());
            row.put("prefix1Val", r.getPrefix1Val());
            row.put("prefix2Type", r.getPrefix2Type());
            row.put("prefix2Val", r.getPrefix2Val());
            row.put("seqLength", r.getSeqLength());
            row.put("seqStart", r.getSeqStart());
            row.put("resetCycle", r.getResetCycle());
            row.put("sepChar", r.getSepChar());
            row.put("autoFillGap", Boolean.TRUE.equals(r.getAutoFillGap()));
            row.put("preview", codeGeneratorService.previewSample(r));
            row.put("version", r.getVersion());
            return row;
        }).toList();
    }

    @Transactional
    public Map<String, Object> updateCodeRule(Long id, String codingMode, String prefix1Val, String prefix2Type,
                                              String prefix2Val, Integer seqLength, String resetCycle, String sepChar) {
        TenantContext ctx = TenantContextHolder.require();
        SysCodeRule r = codeRuleMapper.selectOne(new LambdaQueryWrapper<SysCodeRule>()
                .eq(SysCodeRule::getBookId, ctx.bookId())
                .eq(SysCodeRule::getId, id));
        if (r == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "编码规则不存在");
        }
        if (codingMode != null && !codingMode.isBlank()) r.setCodingMode(codingMode);
        if (prefix1Val != null) r.setPrefix1Val(prefix1Val.trim().toUpperCase());
        if (prefix2Type != null && !prefix2Type.isBlank()) r.setPrefix2Type(prefix2Type);
        if (prefix2Val != null) r.setPrefix2Val(prefix2Val);
        if (seqLength != null && seqLength >= 3 && seqLength <= 6) r.setSeqLength(seqLength);
        if (resetCycle != null && !resetCycle.isBlank()) r.setResetCycle(resetCycle);
        if (sepChar != null) r.setSepChar(sepChar);
        r.setAutoFillGap(false); // 首版固定关闭补空号，防止回收站恢复撞号
        r.setUpdatedBy(ctx.memberId());
        r.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        codeRuleMapper.updateById(r);
        auditLogService.append("SYSTEM", "CODE_RULE_UPDATE", "CODE_RULE", r.getId(), r.getTargetType(),
                null, Map.of("preview", codeGeneratorService.previewSample(r)));
        return Map.of("id", r.getId(), "preview", codeGeneratorService.previewSample(r));
    }

    // ---------- 枚举档案 SYS-22 ----------
    public List<Map<String, Object>> listEnums(String typeCode) {
        TenantContext ctx = TenantContextHolder.require();
        LambdaQueryWrapper<SysEnumType> tq = new LambdaQueryWrapper<SysEnumType>()
                .eq(SysEnumType::getBookId, ctx.bookId())
                .orderByAsc(SysEnumType::getId);
        if (typeCode != null && !typeCode.isBlank()) {
            tq.eq(SysEnumType::getTypeCode, typeCode);
        }
        List<SysEnumType> types = enumTypeMapper.selectList(tq);
        List<SysEnumValue> allValues = enumValueMapper.selectList(new LambdaQueryWrapper<SysEnumValue>()
                .eq(SysEnumValue::getBookId, ctx.bookId())
                .orderByAsc(SysEnumValue::getSortOrder)
                .orderByAsc(SysEnumValue::getId));
        Map<String, List<SysEnumValue>> byType = new LinkedHashMap<>();
        for (SysEnumValue v : allValues) {
            byType.computeIfAbsent(v.getTypeCode(), k -> new ArrayList<>()).add(v);
        }
        return types.stream().map(t -> Map.<String, Object>of(
                "typeCode", t.getTypeCode(),
                "typeName", t.getTypeName(),
                "isPreset", Boolean.TRUE.equals(t.getIsPreset()),
                "items", byType.getOrDefault(t.getTypeCode(), List.of())
        )).toList();
    }

    @Transactional
    public SysEnumValue createEnumValue(String typeCode, String itemCode, String itemName, Integer sortOrder) {
        TenantContext ctx = TenantContextHolder.require();
        Long typeCnt = enumTypeMapper.selectCount(new LambdaQueryWrapper<SysEnumType>()
                .eq(SysEnumType::getBookId, ctx.bookId())
                .eq(SysEnumType::getTypeCode, typeCode));
        if (typeCnt == null || typeCnt == 0) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "枚举类型不存在：" + typeCode);
        }
        String code = itemCode.trim().toUpperCase();
        Long dup = enumValueMapper.selectCount(new LambdaQueryWrapper<SysEnumValue>()
                .eq(SysEnumValue::getBookId, ctx.bookId())
                .eq(SysEnumValue::getTypeCode, typeCode)
                .eq(SysEnumValue::getItemCode, code));
        if (dup != null && dup > 0) {
            throw new BizException(ErrorCode.ERR_UNIQUE_CONFLICT, "枚举编码已存在：" + code);
        }
        SysEnumValue v = new SysEnumValue();
        v.setTenantId(ctx.tenantId());
        v.setBookId(ctx.bookId());
        v.setTypeCode(typeCode);
        v.setItemCode(code);
        v.setItemName(itemName.trim());
        v.setSortOrder(sortOrder == null ? 99 : sortOrder);
        v.setIsPreset(false);
        v.setStatus("ENABLED");
        v.setVersion(0);
        v.setUpdatedBy(ctx.memberId());
        v.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        enumValueMapper.insert(v);
        auditLogService.append("SYSTEM", "ENUM_CREATE", "ENUM", v.getId(), typeCode + ":" + code, null, Map.of("itemName", v.getItemName()));
        return v;
    }

    @Transactional
    public SysEnumValue disableEnumValue(Long id) {
        TenantContext ctx = TenantContextHolder.require();
        SysEnumValue v = enumValueMapper.selectOne(new LambdaQueryWrapper<SysEnumValue>()
                .eq(SysEnumValue::getBookId, ctx.bookId())
                .eq(SysEnumValue::getId, id));
        if (v == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "枚举项不存在");
        }
        v.setStatus("DISABLED");
        v.setUpdatedBy(ctx.memberId());
        v.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        enumValueMapper.updateById(v);
        auditLogService.append("SYSTEM", "ENUM_DISABLE", "ENUM", v.getId(), v.getTypeCode() + ":" + v.getItemCode(), null, Map.of("status", "DISABLED"));
        return v;
    }

    // ---------- 系统操作日志 SYS-32 ----------
    public PageResult<SysAuditLog> pageAuditLogs(int page, int size, String moduleCode, String keyword) {
        TenantContext ctx = TenantContextHolder.require();
        LambdaQueryWrapper<SysAuditLog> qw = new LambdaQueryWrapper<SysAuditLog>()
                .eq(SysAuditLog::getBookId, ctx.bookId())
                .orderByDesc(SysAuditLog::getCreatedAt);
        if (moduleCode != null && !moduleCode.isBlank()) {
            qw.eq(SysAuditLog::getModuleCode, moduleCode);
        }
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like(SysAuditLog::getSummary, keyword)
                    .or().like(SysAuditLog::getResourceNo, keyword)
                    .or().like(SysAuditLog::getOperatorName, keyword)
                    .or().like(SysAuditLog::getActionCode, keyword));
        }
        Page<SysAuditLog> res = auditLogMapper.selectPage(new Page<>(page, size), qw);
        return new PageResult<>(res.getRecords(), res.getTotal(), page, size);
    }
}
