package com.shengyitong.erp.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.shengyitong.erp.common.api.BizException;
import com.shengyitong.erp.common.api.ErrorCode;
import com.shengyitong.erp.common.api.PageResult;
import com.shengyitong.erp.common.audit.AuditLogService;
import com.shengyitong.erp.common.audit.SysAuditLog;
import com.shengyitong.erp.common.audit.SysAuditLogMapper;
import com.shengyitong.erp.common.config.TenantBootstrapHook;
import com.shengyitong.erp.common.context.TenantContext;
import com.shengyitong.erp.common.context.TenantContextHolder;
import com.shengyitong.erp.platform.entity.SysBook;
import com.shengyitong.erp.platform.service.TenantAdminService;
import com.shengyitong.erp.system.entity.SysAuditSetting;
import com.shengyitong.erp.system.entity.SysBookOption;
import com.shengyitong.erp.system.entity.SysCodeRule;
import com.shengyitong.erp.system.entity.SysDocTemplate;
import com.shengyitong.erp.system.entity.SysDocTemplateField;
import com.shengyitong.erp.system.entity.SysEnumType;
import com.shengyitong.erp.system.entity.SysEnumValue;
import com.shengyitong.erp.system.mapper.SysAuditSettingMapper;
import com.shengyitong.erp.system.mapper.SysBookOptionMapper;
import com.shengyitong.erp.system.mapper.SysCodeRuleMapper;
import com.shengyitong.erp.system.mapper.SysDocTemplateFieldMapper;
import com.shengyitong.erp.system.mapper.SysDocTemplateMapper;
import com.shengyitong.erp.system.mapper.SysEnumTypeMapper;
import com.shengyitong.erp.system.mapper.SysEnumValueMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 账套内系统配置引擎（1:1 对齐畅捷通·好生意：选项 / 审核 / 单据模板 / 编码规则 / 枚举字典 / 操作日志）。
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
    private final JdbcTemplate jdbcTemplate;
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
                               JdbcTemplate jdbcTemplate,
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
        this.jdbcTemplate = jdbcTemplate;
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
                // 1) 营销设置（4 项）
                new OptDef("MARKETING", "new_sku_days", "15", "NONE"),
                new OptDef("MARKETING", "slow_moving_days", "90", "NONE"),
                new OptDef("MARKETING", "sleep_customer_days", "90", "NONE"),
                new OptDef("MARKETING", "lost_customer_days", "180", "NONE"),

                // 2) 采购设置（12 项）
                new OptDef("PURCHASE", "po_require_pr", "false", "NONE"),
                new OptDef("PURCHASE", "pur_receipt_require_po", "false", "NONE"),
                new OptDef("PURCHASE", "pur_return_require_source", "true", "NONE"),
                new OptDef("PURCHASE", "allow_over_receipt", "false", "NONE"),
                new OptDef("PURCHASE", "allow_over_so_purchase", "true", "NONE"),
                new OptDef("PURCHASE", "smart_replenishment_enabled", "false", "NONE"),
                new OptDef("PURCHASE", "max_purchase_price_control", "NONE", "NONE"),
                new OptDef("PURCHASE", "pur_duplicate_sku_prompt", "true", "NONE"),
                new OptDef("PURCHASE", "pur_price_change_arrow", "true", "NONE"),
                new OptDef("PURCHASE", "zero_price_control", "true", "NONE"),
                new OptDef("PURCHASE", "allow_unapproved_po_deposit", "false", "NONE"),
                new OptDef("PURCHASE", "pur_apportion_by_in_date", "false", "NONE"),

                // 3) 销售设置（19 项）
                new OptDef("SALES", "direct_shipment_enabled", "false", "NONE"),
                new OptDef("SALES", "sale_quote_tax_included", "true", "NONE"),
                new OptDef("SALES", "handle_tax", "true", "AFTER_INIT"),
                new OptDef("SALES", "min_sale_price_control", "NONE", "NONE"),
                new OptDef("SALES", "below_cost_control", "WARN", "NONE"),
                new OptDef("SALES", "price_vs_history_prompt", "false", "NONE"),
                new OptDef("SALES", "sal_price_change_arrow", "true", "NONE"),
                new OptDef("SALES", "sal_default_order_qty", "", "NONE"),
                new OptDef("SALES", "sal_duplicate_sku_prompt", "true", "NONE"),
                new OptDef("SALES", "sal_limit_sku_control", "false", "NONE"),
                new OptDef("SALES", "e_waybill_print_enabled", "false", "NONE"),
                new OptDef("SALES", "allow_over_quote_to_so", "true", "NONE"),
                new OptDef("SALES", "allow_over_delivery", "false", "NONE"),
                new OptDef("SALES", "sal_delivery_require_so", "false", "NONE"),
                new OptDef("SALES", "so_require_quote", "false", "NONE"),
                new OptDef("SALES", "sal_return_require_so", "false", "NONE"),
                new OptDef("SALES", "sal_return_require_source", "true", "NONE"),
                new OptDef("SALES", "sal_zero_price_control", "false", "NONE"),
                new OptDef("SALES", "sal_sign_confirm_enabled", "false", "NONE"),

                // 4) 库存设置（17 项）
                new OptDef("INVENTORY", "float_unit_conversion", "false", "NONE"),
                new OptDef("INVENTORY", "stock_warn_dims", "SKU,WAREHOUSE", "NONE"),
                new OptDef("INVENTORY", "allow_negative_stock", "false", "ALWAYS_LOCKED"),
                new OptDef("INVENTORY", "available_qty_control", "WARN", "NONE"),
                new OptDef("INVENTORY", "avail_in_factors", "PO_IN_TRANSIT,PUR_WAIT_IN,PROD_WAIT_IN,OTHER_IN_TRANSIT,TRANSFER_IN_TRANSIT,REQ_IN_TRANSIT", "NONE"),
                new OptDef("INVENTORY", "avail_out_factors", "SO_LOCKED,SAL_WAIT_OUT,MAT_WAIT_OUT,OTHER_WAIT_OUT,TRANSFER_WAIT_OUT,REQ_WAIT_OUT", "NONE"),
                new OptDef("INVENTORY", "sal_stock_out_stage", "ON_DELIVERY_AUDIT", "NONE"),
                new OptDef("INVENTORY", "one_time_requisition", "false", "NONE"),
                new OptDef("INVENTORY", "costing_dimension", "WAREHOUSE_SKU", "AFTER_INIT"),
                new OptDef("INVENTORY", "costing_method", "MOVING_AVG", "AFTER_INIT"),
                new OptDef("INVENTORY", "same_day_in_before_out", "true", "NONE"),
                new OptDef("INVENTORY", "zero_cost_prompt", "true", "NONE"),
                new OptDef("INVENTORY", "inbound_cost_source", "LAST_IN", "NONE"),
                new OptDef("INVENTORY", "zero_cost_out_source", "LAST_IN", "NONE"),
                new OptDef("INVENTORY", "manual_out_cost_enabled", "false", "NONE"),
                new OptDef("INVENTORY", "abnormal_cost_pct", "0", "NONE"),
                new OptDef("INVENTORY", "quick_adjust_stock_in_report", "false", "NONE"),

                // 5) 资金设置（10 项）
                new OptDef("FINANCE", "writeoff_mode", "BY_DOCUMENT", "NONE"),
                new OptDef("FINANCE", "writeoff_strict_by_order", "false", "NONE"),
                new OptDef("FINANCE", "writeoff_date_rule", "SYSTEM_TIME", "NONE"),
                new OptDef("FINANCE", "init_partner_unique_control", "false", "NONE"),
                new OptDef("FINANCE", "modify_after_writeoff", "false", "NONE"),
                new OptDef("FINANCE", "customer_credit_control", "false", "NONE"),
                new OptDef("FINANCE", "payment_fee_enabled", "false", "NONE"),
                new OptDef("FINANCE", "ext_journal_allow_delete", "false", "NONE"),
                new OptDef("FINANCE", "ext_journal_modify_control", "PARTIAL", "NONE"),
                new OptDef("FINANCE", "partner_balance_popup_fields", "CREDIT,CREDIT_BAL,BALANCE", "NONE"),

                // 6) 通用设置（22 项）
                new OptDef("GENERAL", "multi_currency_enabled", "false", "NONE"),
                new OptDef("GENERAL", "sku_attribute_enabled", "false", "NONE"),
                new OptDef("GENERAL", "batch_manage_enabled", "false", "NONE"),
                new OptDef("GENERAL", "shelf_life_enabled", "false", "NONE"),
                new OptDef("GENERAL", "serial_no_enabled", "false", "NONE"),
                new OptDef("GENERAL", "allow_multi_sku_per_barcode", "false", "NONE"),
                new OptDef("GENERAL", "scan_merge_same_sku_pc", "true", "NONE"),
                new OptDef("GENERAL", "allow_disable_partner_with_bal", "false", "NONE"),
                new OptDef("GENERAL", "allow_duplicate_partner_name", "false", "NONE"),
                new OptDef("GENERAL", "deny_dup_sku_name_spec", "false", "NONE"),
                new OptDef("GENERAL", "sku_fuzzy_fields", "BARCODE,CODE,NAME,SPEC,ALIAS,BRAND", "NONE"),
                new OptDef("GENERAL", "sku_match_mode", "FULL_FUZZY", "NONE"),
                new OptDef("GENERAL", "partner_fuzzy_fields", "CODE,NAME,SHORT_NAME,CONTACT,MOBILE", "NONE"),
                new OptDef("GENERAL", "both_partner_code_rule", "CUSTOMER", "NONE"),
                new OptDef("GENERAL", "both_partner_audit_rule", "CUSTOMER", "NONE"),
                new OptDef("GENERAL", "qty_decimal_scale", "4", "NONE"),
                new OptDef("GENERAL", "price_decimal_scale", "6", "NONE"),
                new OptDef("GENERAL", "amount_decimal_scale", "2", "ALWAYS_LOCKED"),
                new OptDef("GENERAL", "attachment_max_mb", "50", "NONE"),
                new OptDef("GENERAL", "image_max_mb", "10", "NONE"),
                new OptDef("GENERAL", "doc_tab_open_mode", "PER_DOC_TYPE", "NONE"),
                new OptDef("GENERAL", "partial_detail_perm_mode", "DENY_ALL", "NONE"),
                new OptDef("GENERAL", "table_font_size", "DEFAULT", "NONE"),
                new OptDef("GENERAL", "table_row_height", "MEDIUM", "NONE"),
                new OptDef("GENERAL", "field_layout_mode", "LEFT_RIGHT", "NONE"),
                new OptDef("GENERAL", "inline_create_partner_mode", "MODAL", "NONE"),
                new OptDef("GENERAL", "inline_create_sku_mode", "MODAL", "NONE"),
                new OptDef("GENERAL", "allow_print_unsaved_doc", "false", "NONE"),
                new OptDef("GENERAL", "draft_reopen_today_date", "false", "NONE"),
                new OptDef("GENERAL", "cell_formula_calc_enabled", "true", "NONE"),
                new OptDef("GENERAL", "enum_enter_quick_create", "false", "NONE"),

                // 7) 安全设置（1 项）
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
        // 1:1 对齐畅捷通·好生意 6 大模块 34 种单据/档案审核开关
        List<String[]> defs = List.of(
                // 客户中心
                new String[]{"CUSTOMER_CENTER", "CC_CUSTOMER", "0"},
                new String[]{"CUSTOMER_CENTER", "CC_SUPPLIER", "0"},
                // 销售管理
                new String[]{"SALES", "SAL_QUOTE", "0"},
                new String[]{"SALES", "SO", "0"},
                new String[]{"SALES", "SAL_DELIVERY", "1"},
                new String[]{"SALES", "SAL_RETURN", "1"},
                // 采购管理
                new String[]{"PURCHASE", "PR", "0"},
                new String[]{"PURCHASE", "PO", "0"},
                new String[]{"PURCHASE", "PUR_RECEIPT", "1"},
                new String[]{"PURCHASE", "PUR_RETURN", "1"},
                // 库存核算
                new String[]{"INVENTORY", "INV_TRANSFORM", "1"},
                new String[]{"INVENTORY", "INV_PROD_IN", "1"},
                new String[]{"INVENTORY", "INV_OTHER_IN", "0"},
                new String[]{"INVENTORY", "INV_MAT_OUT", "1"},
                new String[]{"INVENTORY", "INV_OTHER_OUT", "1"},
                new String[]{"INVENTORY", "INV_REQ", "0"},
                new String[]{"INVENTORY", "INV_TRANSFER", "1"},
                new String[]{"INVENTORY", "INV_ASSEMBLE", "1"},
                new String[]{"INVENTORY", "INV_PART_STOCKTAKE", "1"},
                new String[]{"INVENTORY", "INV_STOCKTAKE", "1"},
                new String[]{"INVENTORY", "INV_COST_ADJ", "1"},
                // 资金管理
                new String[]{"FINANCE", "FIN_BANK_TRANSFER", "1"},
                new String[]{"FINANCE", "FIN_RECEIPT", "1"},
                new String[]{"FINANCE", "FIN_PAYMENT", "1"},
                new String[]{"FINANCE", "FIN_OTHER_INCOME", "1"},
                new String[]{"FINANCE", "FIN_EXPENSE", "1"},
                new String[]{"FINANCE", "FIN_AR_AP_ADJ", "1"},
                new String[]{"FINANCE", "FIN_FX_ADJ", "1"},
                new String[]{"FINANCE", "FIN_PRE_AR_OFFSET", "1"},
                new String[]{"FINANCE", "FIN_PRE_AP_OFFSET", "1"},
                // 基础信息
                new String[]{"MASTER", "MST_SKU_CERT", "0"},
                new String[]{"MASTER", "MST_CUST_QUAL", "0"},
                new String[]{"MASTER", "MST_SUPP_QUAL", "0"},
                new String[]{"MASTER", "MST_CUSTOMER", "0"},
                new String[]{"MASTER", "MST_SUPPLIER", "0"},
                new String[]{"MASTER", "MST_SKU", "0"},
                new String[]{"MASTER", "MST_BOM", "0"}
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
                // 单据编码（采购 / 销售 / 库存 / 资金）
                new RuleDef("DOCUMENT", "PR", "PQ", "DATE", "YYYYMMDD", 3, "DAY", "-"),
                new RuleDef("DOCUMENT", "PO", "PO", "DATE", "YYYYMMDD", 4, "DAY", "-"),
                new RuleDef("DOCUMENT", "PUR_RECEIPT", "PS", "DATE", "YYYYMMDD", 4, "DAY", "-"),
                new RuleDef("DOCUMENT", "PUR_RETURN", "PT", "DATE", "YYYYMMDD", 4, "DAY", "-"),
                new RuleDef("DOCUMENT", "FIN_PRE_AP_OFFSET", "YF", "DATE", "YYYYMMDD", 4, "DAY", "-"),
                new RuleDef("DOCUMENT", "PUR_APPORTION", "PF", "DATE", "YYYYMMDD", 4, "DAY", "-"),
                new RuleDef("DOCUMENT", "SAL_QUOTE", "BJ", "DATE", "YYYYMMDD", 4, "DAY", "-"),
                new RuleDef("DOCUMENT", "SO", "SO", "DATE", "YYYYMMDD", 4, "DAY", "-"),
                new RuleDef("DOCUMENT", "SAL_DELIVERY", "SA", "DATE", "YYYYMMDD", 4, "DAY", "-"),
                new RuleDef("DOCUMENT", "INV_OTHER_IN", "OIN", "DATE", "YYYYMMDD", 4, "DAY", "-"),
                new RuleDef("DOCUMENT", "INV_OTHER_OUT", "OOT", "DATE", "YYYYMMDD", 4, "DAY", "-"),
                new RuleDef("DOCUMENT", "INV_TRANSFER", "DB", "DATE", "YYYYMMDD", 4, "DAY", "-"),
                new RuleDef("DOCUMENT", "INV_STOCKTAKE", "PD", "DATE", "YYYYMMDD", 4, "DAY", "-"),
                new RuleDef("DOCUMENT", "INV_COST_ADJ", "CB", "DATE", "YYYYMMDD", 4, "DAY", "-"),
                new RuleDef("DOCUMENT", "FIN_RECEIPT", "SK", "DATE", "YYYYMMDD", 4, "DAY", "-"),
                new RuleDef("DOCUMENT", "FIN_PAYMENT", "FK", "DATE", "YYYYMMDD", 4, "DAY", "-"),
                // 档案编码（商品 / 项目 / 商品分类 / 往来单位分类 / 客户 / 供应商 / 仓库 / 员工 / 结算账户）
                new RuleDef("MASTER", "SKU", "SKU", "EMPTY", null, 5, "NEVER", "-"),
                new RuleDef("MASTER", "PROJECT", "XM", "EMPTY", null, 4, "NEVER", "-"),
                new RuleDef("MASTER", "SKU_CATEGORY", "FL", "EMPTY", null, 3, "NEVER", "-"),
                new RuleDef("MASTER", "PARTNER_CATEGORY", "WLFL", "EMPTY", null, 3, "NEVER", "-"),
                new RuleDef("MASTER", "CUSTOMER", "KH", "EMPTY", null, 4, "NEVER", "-"),
                new RuleDef("MASTER", "SUPPLIER", "GYS", "EMPTY", null, 4, "NEVER", "-"),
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
        types.put("GENDER", "性别");
        types.put("PRICE_LEVEL", "价格等级");
        types.put("CUSTOMER_LEVEL", "客户等级");
        types.put("PAYMENT_TERM", "付款条件");
        types.put("ACCOUNT_TYPE", "账号类型");
        types.put("DELIVERY_METHOD", "配送方式");
        types.put("TAXPAYER_TYPE", "纳税人类型");
        types.put("CONTACT_WAY", "联络方式");
        types.put("PARTNER_NATURE", "往来单位性质");
        types.put("ADDRESS_TAG", "地址标签");
        types.put("AFTER_SALE_REASON", "售后原因");
        types.put("OTHER_IN_REASON", "其他入库原因");
        types.put("OTHER_OUT_REASON", "其他出库原因");

        Map<String, List<String[]>> values = new LinkedHashMap<>();
        values.put("GENDER", List.of(new String[]{"0", "保密"}, new String[]{"1", "男"}, new String[]{"2", "女"}));
        values.put("PRICE_LEVEL", List.of(new String[]{"RETAIL", "零售价"}, new String[]{"WHOLESALE", "批发价"}, new String[]{"LEVEL1", "一级批发价"}, new String[]{"LEVEL2", "二级批发价"}));
        values.put("CUSTOMER_LEVEL", List.of(new String[]{"VIP", "核心大客户"}, new String[]{"WHOLESALE", "批发客户"}, new String[]{"RETAIL", "零售散客"}));
        values.put("PAYMENT_TERM", List.of(new String[]{"CASH", "现结"}, new String[]{"MONTHLY_30", "月结30天"}, new String[]{"MONTHLY_60", "月结60天"}, new String[]{"PREPAY", "先款后货"}));
        values.put("ACCOUNT_TYPE", List.of(new String[]{"CASH", "现金"}, new String[]{"BANK", "银行"}, new String[]{"WECHAT", "微信"}, new String[]{"ALIPAY", "支付宝"}, new String[]{"OTHER", "其他"}));
        values.put("DELIVERY_METHOD", List.of(new String[]{"SELF", "自提"}, new String[]{"EXPRESS", "快递"}, new String[]{"LOGISTICS", "物流托运"}, new String[]{"OWN_TRUCK", "自有车队配送"}));
        values.put("TAXPAYER_TYPE", List.of(new String[]{"GENERAL", "一般纳税人"}, new String[]{"SMALL", "小规模纳税人"}, new String[]{"PERSONAL", "个人"}));
        values.put("CONTACT_WAY", List.of(new String[]{"PHONE", "电话拜访"}, new String[]{"WECHAT", "微信沟通"}, new String[]{"VISIT", "上门拜访"}));
        values.put("PARTNER_NATURE", List.of(new String[]{"ENTERPRISE", "企业"}, new String[]{"INDIVIDUAL", "个体工商户"}, new String[]{"PERSON", "自然人"}));
        values.put("ADDRESS_TAG", List.of(new String[]{"COMPANY", "公司"}, new String[]{"WAREHOUSE", "仓库"}, new String[]{"STORE", "门店"}));
        values.put("AFTER_SALE_REASON", List.of(new String[]{"QUALITY", "质量问题"}, new String[]{"DAMAGED", "运输破损"}, new String[]{"WRONG_SKU", "发错货"}));
        values.put("OTHER_IN_REASON", List.of(new String[]{"GIFT_IN", "获赠入库"}, new String[]{"GAIN_IN", "盘盈补录"}, new String[]{"OTHER_IN", "其他调整入库"}));
        values.put("OTHER_OUT_REASON", List.of(new String[]{"DAMAGE_OUT", "报损出库"}, new String[]{"SAMPLE_OUT", "样品领用"}, new String[]{"LOSS_OUT", "盘亏出库"}));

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
        seedDocType(tenantId, bookId, now);
    }

    private void seedDocType(Long tenantId, Long bookId, LocalDateTime now) {
        Long cnt = enumTypeMapper.selectCount(new LambdaQueryWrapper<SysEnumType>()
                .eq(SysEnumType::getTenantId, tenantId)
                .eq(SysEnumType::getBookId, bookId)
                .eq(SysEnumType::getTypeCode, DocTypeCatalog.TYPE_CODE));
        if (cnt == null || cnt == 0) {
            SysEnumType type = new SysEnumType();
            type.setTenantId(tenantId);
            type.setBookId(bookId);
            type.setTypeCode(DocTypeCatalog.TYPE_CODE);
            type.setTypeName("单据类型");
            type.setIsPreset(true);
            type.setCreatedAt(now);
            enumTypeMapper.insert(type);
        }
        int order = 1;
        for (DocTypeCatalog.Entry entry : DocTypeCatalog.entries()) {
            Long vcnt = enumValueMapper.selectCount(new LambdaQueryWrapper<SysEnumValue>()
                    .eq(SysEnumValue::getTenantId, tenantId)
                    .eq(SysEnumValue::getBookId, bookId)
                    .eq(SysEnumValue::getTypeCode, DocTypeCatalog.TYPE_CODE)
                    .eq(SysEnumValue::getItemCode, entry.enumCode()));
            if (vcnt != null && vcnt > 0) {
                order++;
                continue;
            }
            SysEnumValue value = new SysEnumValue();
            value.setTenantId(tenantId);
            value.setBookId(bookId);
            value.setTypeCode(DocTypeCatalog.TYPE_CODE);
            value.setItemCode(entry.enumCode());
            value.setItemName(entry.name());
            value.setSortOrder(order++);
            value.setIsPreset(true);
            value.setStatus("ENABLED");
            value.setVersion(0);
            value.setUpdatedAt(now);
            enumValueMapper.insert(value);
        }
    }

    private void seedTemplates(Long tenantId, Long bookId, LocalDateTime now) {
        for (String docType : DocTemplateCatalog.allDocTypes()) {
            seedTemplateForDocType(tenantId, bookId, docType, 1, now);
        }
    }

    private void seedTemplateForDocType(Long tenantId, Long bookId, String docType, int version, LocalDateTime now) {
        if (version == 1) {
            Long cnt = templateMapper.selectCount(new LambdaQueryWrapper<SysDocTemplate>()
                    .eq(SysDocTemplate::getTenantId, tenantId)
                    .eq(SysDocTemplate::getBookId, bookId)
                    .eq(SysDocTemplate::getDocType, docType));
            if (cnt != null && cnt > 0) return;
        }
        SysDocTemplate tpl = new SysDocTemplate();
        tpl.setTenantId(tenantId);
        tpl.setBookId(bookId);
        tpl.setDocType(docType);
        tpl.setTemplateVersion(version);
        tpl.setIsActive(true);
        tpl.setMemoryConfigJson(DocTemplateCatalog.defaultMemoryConfigJson());
        tpl.setLayoutConfigJson(DocTemplateCatalog.defaultLayoutConfigJson());
        tpl.setCreatedAt(now);
        templateMapper.insert(tpl);

        Map<String, Integer> secSort = new LinkedHashMap<>();
        for (DocTemplateCatalog.TplFieldDef f : DocTemplateCatalog.defaultFieldsFor(docType)) {
            int nextSort = secSort.merge(f.sec(), 1, Integer::sum);
            SysDocTemplateField tf = buildFieldFromDef(tenantId, bookId, tpl.getId(), f, nextSort);
            templateFieldMapper.insert(tf);
        }
    }

    private SysDocTemplateField buildFieldFromDef(Long tenantId, Long bookId, Long tplId,
                                                  DocTemplateCatalog.TplFieldDef f, int sortOrder) {
        SysDocTemplateField tf = new SysDocTemplateField();
        tf.setTenantId(tenantId);
        tf.setBookId(bookId);
        tf.setTemplateId(tplId);
        tf.setSection(f.sec());
        tf.setFieldKey(f.key());
        tf.setBaseLabel(f.label());
        tf.setDisplayName(f.label());
        tf.setPrintName(f.label());
        tf.setDataType(f.dataType());
        tf.setEnumTypeCode(f.enumCode());
        tf.setRefSource(f.refSource());
        tf.setHelpTip(f.helpTip());
        tf.setIsCustom(false);
        tf.setIsCore(f.core());
        tf.setIsSystemReadonly(f.sysRo());
        tf.setVisible(f.visible());
        tf.setRequired(f.req());
        tf.setReadonly(f.sysRo());
        tf.setColWidth(f.width());
        tf.setColSpan(f.colSpan() == null ? 1 : f.colSpan());
        tf.setFixedPos("NONE");
        tf.setShowSum(f.sum());
        tf.setSortOrder(sortOrder);
        return tf;
    }

    // ---------- 选项设置 SYS-01 ----------
    public List<SysBookOption> listOptions(String group) {
        TenantContext ctx = TenantContextHolder.require();
        SysBook book = tenantAdminService.getCurrentBook();
        seedOptions(ctx.tenantId(), ctx.bookId(), "ENABLED".equals(book.getInitStatus()), LocalDateTime.now(ZoneOffset.UTC));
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
        seedOptions(ctx.tenantId(), ctx.bookId(), bookEnabled, now);

        for (Map.Entry<String, String> entry : updates.entrySet()) {
            SysBookOption opt = optionMapper.selectOne(new LambdaQueryWrapper<SysBookOption>()
                    .eq(SysBookOption::getBookId, ctx.bookId())
                    .eq(SysBookOption::getOptionKey, entry.getKey()));
            if (opt == null) {
                throw new BizException(ErrorCode.ERR_NOT_FOUND, "未知系统选项：" + entry.getKey());
            }
            String targetVal = entry.getValue() == null ? "" : entry.getValue();
            if (targetVal.equals(opt.getOptionValue())) {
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
            opt.setOptionValue(targetVal);
            opt.setUpdatedBy(ctx.memberId());
            opt.setUpdatedAt(now);
            optionMapper.updateById(opt);
            auditLogService.append("SYSTEM", "OPTION_UPDATE", "OPTION", opt.getId(), opt.getOptionKey(),
                    Map.of("value", oldVal), Map.of("value", targetVal));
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
        seedAuditSettings(ctx.tenantId(), ctx.bookId(), LocalDateTime.now(ZoneOffset.UTC));
        return auditSettingMapper.selectList(new LambdaQueryWrapper<SysAuditSetting>()
                .eq(SysAuditSetting::getBookId, ctx.bookId())
                .orderByAsc(SysAuditSetting::getId));
    }

    public boolean flag(String optionKey, boolean defaultValue) {
        TenantContext ctx = TenantContextHolder.require();
        SysBookOption opt = optionMapper.selectOne(new LambdaQueryWrapper<SysBookOption>()
                .eq(SysBookOption::getBookId, ctx.bookId())
                .eq(SysBookOption::getOptionKey, optionKey)
                .last("LIMIT 1"));
        if (opt == null || opt.getOptionValue() == null || opt.getOptionValue().isBlank()) {
            return defaultValue;
        }
        String value = opt.getOptionValue().trim();
        return "true".equalsIgnoreCase(value) || "1".equals(value) || "yes".equalsIgnoreCase(value);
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
        seedAuditSettings(ctx.tenantId(), ctx.bookId(), now);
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
    public Map<String, Object> getTemplateCatalog() {
        return Map.of(
                "groups", DocTemplateCatalog.tree(),
                "refAttributes", DocTemplateCatalog.refAttributeCatalog()
        );
    }

    public Map<String, Object> getActiveTemplate(String docType) {
        TenantContext ctx = TenantContextHolder.require();
        SysDocTemplate tpl = templateMapper.selectOne(new LambdaQueryWrapper<SysDocTemplate>()
                .eq(SysDocTemplate::getBookId, ctx.bookId())
                .eq(SysDocTemplate::getDocType, docType)
                .eq(SysDocTemplate::getIsActive, true)
                .orderByDesc(SysDocTemplate::getTemplateVersion)
                .last("LIMIT 1"));
        if (tpl == null) {
            seedTemplateForDocType(ctx.tenantId(), ctx.bookId(), docType, 1, LocalDateTime.now(ZoneOffset.UTC));
            tpl = templateMapper.selectOne(new LambdaQueryWrapper<SysDocTemplate>()
                    .eq(SysDocTemplate::getBookId, ctx.bookId())
                    .eq(SysDocTemplate::getDocType, docType)
                    .eq(SysDocTemplate::getIsActive, true)
                    .last("LIMIT 1"));
        }
        if (tpl == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "未配置该单据模板：" + docType);
        }
        // 老租户模板无感补齐：补齐默认记忆/布局JSON，并增量补齐新增标准字段与 refSource/helpTip 元数据
        boolean tplDirty = false;
        if (tpl.getMemoryConfigJson() == null || tpl.getMemoryConfigJson().isBlank()) {
            tpl.setMemoryConfigJson(DocTemplateCatalog.defaultMemoryConfigJson());
            tplDirty = true;
        }
        if (tpl.getLayoutConfigJson() == null || tpl.getLayoutConfigJson().isBlank()) {
            tpl.setLayoutConfigJson(DocTemplateCatalog.defaultLayoutConfigJson());
            tplDirty = true;
        }
        if (tplDirty) {
            templateMapper.updateById(tpl);
        }

        List<SysDocTemplateField> fields = templateFieldMapper.selectList(new LambdaQueryWrapper<SysDocTemplateField>()
                .eq(SysDocTemplateField::getBookId, ctx.bookId())
                .eq(SysDocTemplateField::getTemplateId, tpl.getId())
                .orderByAsc(SysDocTemplateField::getSection)
                .orderByAsc(SysDocTemplateField::getSortOrder));

        Map<String, SysDocTemplateField> existingByKey = new LinkedHashMap<>();
        Map<String, Integer> maxSortBySec = new LinkedHashMap<>();
        for (SysDocTemplateField f : fields) {
            existingByKey.put(f.getSection() + ":" + f.getFieldKey(), f);
            maxSortBySec.merge(f.getSection(), f.getSortOrder() == null ? 0 : f.getSortOrder(), Math::max);
        }
        boolean addedNew = false;
        for (DocTemplateCatalog.TplFieldDef def : DocTemplateCatalog.defaultFieldsFor(docType)) {
            String k = def.sec() + ":" + def.key();
            SysDocTemplateField exist = existingByKey.get(k);
            if (exist == null) {
                int nextSort = maxSortBySec.merge(def.sec(), 1, Integer::sum);
                SysDocTemplateField nf = buildFieldFromDef(ctx.tenantId(), ctx.bookId(), tpl.getId(), def, nextSort);
                templateFieldMapper.insert(nf);
                addedNew = true;
            } else {
                boolean fDirty = false;
                if (exist.getRefSource() == null && def.refSource() != null) {
                    exist.setRefSource(def.refSource());
                    fDirty = true;
                }
                if (exist.getHelpTip() == null && def.helpTip() != null) {
                    exist.setHelpTip(def.helpTip());
                    fDirty = true;
                }
                if (exist.getColSpan() == null) {
                    exist.setColSpan(def.colSpan() == null ? 1 : def.colSpan());
                    fDirty = true;
                }
                if (fDirty) {
                    templateFieldMapper.updateById(exist);
                }
            }
        }
        if (addedNew) {
            fields = templateFieldMapper.selectList(new LambdaQueryWrapper<SysDocTemplateField>()
                    .eq(SysDocTemplateField::getBookId, ctx.bookId())
                    .eq(SysDocTemplateField::getTemplateId, tpl.getId())
                    .orderByAsc(SysDocTemplateField::getSection)
                    .orderByAsc(SysDocTemplateField::getSortOrder));
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", tpl.getId());
        result.put("docType", tpl.getDocType());
        result.put("templateVersion", tpl.getTemplateVersion());
        result.put("memoryConfigJson", tpl.getMemoryConfigJson());
        result.put("layoutConfigJson", tpl.getLayoutConfigJson());
        result.put("fields", fields);
        return result;
    }

    public record TemplateFieldUpdate(
            String section,
            String fieldKey,
            String displayName,
            String printName,
            String defaultValue,
            String dataType,
            String enumTypeCode,
            String refSource,
            String parentFieldKey,
            String helpTip,
            Boolean isCustom,
            Boolean visible,
            Boolean required,
            Boolean readonly,
            Integer colWidth,
            Integer colSpan,
            String fixedPos,
            Boolean showSum,
            Integer sortOrder
    ) {}

    @Transactional
    public Map<String, Object> saveTemplate(String docType, List<TemplateFieldUpdate> fieldUpdates) {
        return saveTemplate(docType, fieldUpdates, null, null);
    }

    @Transactional
    public Map<String, Object> saveTemplate(String docType, List<TemplateFieldUpdate> fieldUpdates, String memoryConfigJson) {
        return saveTemplate(docType, fieldUpdates, memoryConfigJson, null);
    }

    @Transactional
    public Map<String, Object> saveTemplate(String docType, List<TemplateFieldUpdate> fieldUpdates,
                                            String memoryConfigJson, String layoutConfigJson) {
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

        long headerCustom = 0;
        long bodyCustom = 0;
        long footerCustom = 0;
        for (TemplateFieldUpdate u : fieldUpdates) {
            String key = u.section() + ":" + u.fieldKey();
            SysDocTemplateField base = existingMap.get(key);
            boolean isCore = base != null && Boolean.TRUE.equals(base.getIsCore());
            boolean isSysRo = base != null && Boolean.TRUE.equals(base.getIsSystemReadonly());
            boolean isRefDerived = u.parentFieldKey() != null && !u.parentFieldKey().isBlank();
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
            if ((Boolean.TRUE.equals(u.isCustom()) || base == null) && !isRefDerived) {
                if ("HEADER".equals(u.section())) headerCustom++;
                if ("BODY".equals(u.section())) bodyCustom++;
                if ("FOOTER".equals(u.section())) footerCustom++;
            }
        }
        if (headerCustom > 10 || bodyCustom > 10 || footerCustom > 10) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "表头、表体、表尾自定义字段各最多 10 个");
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
        newTpl.setMemoryConfigJson(memoryConfigJson != null ? memoryConfigJson : oldTpl.getMemoryConfigJson());
        newTpl.setLayoutConfigJson(layoutConfigJson != null ? layoutConfigJson : oldTpl.getLayoutConfigJson());
        newTpl.setCreatedBy(ctx.memberId());
        newTpl.setCreatedAt(now);
        templateMapper.insert(newTpl);

        int sort = 1;
        for (TemplateFieldUpdate u : fieldUpdates) {
            SysDocTemplateField base = existingMap.get(u.section() + ":" + u.fieldKey());
            boolean isRefDerived = u.parentFieldKey() != null && !u.parentFieldKey().isBlank();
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
            tf.setDataType(u.dataType() != null && !u.dataType().isBlank() ? u.dataType() : (base != null ? base.getDataType() : "TEXT"));
            tf.setEnumTypeCode(u.enumTypeCode() != null ? u.enumTypeCode() : (base != null ? base.getEnumTypeCode() : null));
            tf.setRefSource(u.refSource() != null ? u.refSource() : (base != null ? base.getRefSource() : null));
            tf.setParentFieldKey(u.parentFieldKey() != null ? u.parentFieldKey() : (base != null ? base.getParentFieldKey() : null));
            tf.setHelpTip(u.helpTip() != null ? u.helpTip() : (base != null ? base.getHelpTip() : null));
            tf.setIsCustom(base != null ? Boolean.TRUE.equals(base.getIsCustom()) : (!isRefDerived && Boolean.TRUE.equals(u.isCustom())));
            tf.setIsCore(base != null && Boolean.TRUE.equals(base.getIsCore()));
            tf.setIsSystemReadonly(base != null ? Boolean.TRUE.equals(base.getIsSystemReadonly()) : isRefDerived);
            tf.setVisible(visible);
            tf.setRequired(required);
            tf.setReadonly(Boolean.TRUE.equals(tf.getIsSystemReadonly()) || Boolean.TRUE.equals(u.readonly()));
            tf.setColWidth(u.colWidth() != null ? u.colWidth() : (base != null ? base.getColWidth() : null));
            tf.setColSpan(u.colSpan() != null ? Math.max(1, Math.min(4, u.colSpan())) : (base != null && base.getColSpan() != null ? base.getColSpan() : 1));
            tf.setFixedPos(u.fixedPos() != null ? u.fixedPos() : (base != null ? base.getFixedPos() : "NONE"));
            tf.setShowSum(Boolean.TRUE.equals(u.showSum()));
            tf.setSortOrder(u.sortOrder() != null ? u.sortOrder() : sort++);
            templateFieldMapper.insert(tf);
        }

        auditLogService.append("SYSTEM", "DOC_TEMPLATE_UPDATE", "DOC_TEMPLATE", newTpl.getId(), docType,
                Map.of("version", nextVersion - 1), Map.of("version", nextVersion));
        return getActiveTemplate(docType);
    }

    @Transactional
    public Map<String, Object> resetTemplate(String docType) {
        TenantContext ctx = TenantContextHolder.require();
        Map<String, Object> active = getActiveTemplate(docType);
        Long oldTplId = (Long) active.get("id");
        int nextVersion = ((Integer) active.get("templateVersion")) + 1;
        SysDocTemplate oldTpl = templateMapper.selectById(oldTplId);
        oldTpl.setIsActive(false);
        templateMapper.updateById(oldTpl);
        seedTemplateForDocType(ctx.tenantId(), ctx.bookId(), docType, nextVersion, LocalDateTime.now(ZoneOffset.UTC));
        auditLogService.append("SYSTEM", "DOC_TEMPLATE_RESET", "DOC_TEMPLATE", oldTplId, docType,
                Map.of("version", nextVersion - 1), Map.of("version", nextVersion));
        return getActiveTemplate(docType);
    }

    // ---------- 编码规则 SYS-19 / SYS-20 ----------
    public List<Map<String, Object>> listCodeRules() {
        return listCodeRules(null);
    }

    public List<Map<String, Object>> listCodeRules(String category) {
        TenantContext ctx = TenantContextHolder.require();
        seedCodeRules(ctx.tenantId(), ctx.bookId(), LocalDateTime.now(ZoneOffset.UTC));
        LambdaQueryWrapper<SysCodeRule> qw = new LambdaQueryWrapper<SysCodeRule>()
                .eq(SysCodeRule::getBookId, ctx.bookId());
        if (category != null && !category.isBlank()) {
            qw.eq(SysCodeRule::getTargetCategory, category.trim().toUpperCase());
        }
        List<SysCodeRule> rules = codeRuleMapper.selectList(qw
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
            row.put("prefix3Type", r.getPrefix3Type());
            row.put("prefix3Val", r.getPrefix3Val());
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

    private static final Set<String> DOCUMENT_CODE_TYPES = Set.of(
            "PR", "PO", "PUR_RECEIPT", "PUR_RETURN", "FIN_PRE_AP_OFFSET", "PUR_APPORTION",
            "SAL_QUOTE", "SO", "SAL_DELIVERY", "INV_OTHER_IN", "INV_OTHER_OUT", "INV_TRANSFER",
            "INV_STOCKTAKE", "INV_COST_ADJ", "FIN_RECEIPT", "FIN_PAYMENT");

    private static final Set<String> MASTER_CODE_TYPES = Set.of(
            "SKU", "PROJECT", "SKU_CATEGORY", "PARTNER_CATEGORY", "CUSTOMER", "SUPPLIER",
            "PARTNER", "WAREHOUSE", "ACCOUNT", "EMPLOYEE");

    /** 打开新建时取号。自动编码返回只读编码；手工和极简不取号。未保存放弃允许跳号。 */
    public Map<String, String> reserveCode(String category, String targetType, LocalDate bizDate, boolean take) {
        String cat = category == null || category.isBlank() ? "DOCUMENT" : category.trim().toUpperCase();
        String type = targetType == null ? "" : targetType.trim().toUpperCase();
        Set<String> allowed = switch (cat) {
            case "DOCUMENT" -> DOCUMENT_CODE_TYPES;
            case "MASTER" -> MASTER_CODE_TYPES;
            default -> Set.of();
        };
        if (!allowed.contains(type)) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "未知编码类型");
        }
        TenantContext ctx = TenantContextHolder.require();
        seedCodeRules(ctx.tenantId(), ctx.bookId(), LocalDateTime.now(ZoneOffset.UTC));
        String mode = codeGeneratorService.codingMode(cat, type);
        String code = "";
        if (take && "AUTO".equalsIgnoreCase(mode)) {
            for (int i = 0; i < 50; i++) {
                String candidate = codeGeneratorService.nextCode(cat, type, bizDate);
                if (!"MASTER".equals(cat) || !masterCodeExists(ctx, type, candidate)) {
                    code = candidate;
                    break;
                }
            }
            if (code.isEmpty()) {
                throw new BizException(ErrorCode.ERR_UNIQUE_CONFLICT, "档案编码流水已被占用，请调整编码起始值");
            }
        }
        Map<String, String> result = new LinkedHashMap<>();
        result.put("codingMode", mode);
        result.put("docNo", code);
        result.put("code", code);
        return result;
    }

    private boolean masterCodeExists(TenantContext ctx, String type, String code) {
        String table;
        String column;
        switch (type) {
            case "CUSTOMER", "SUPPLIER", "PARTNER" -> {
                table = "mst_partner";
                column = "partner_code";
            }
            case "SKU" -> {
                table = "mst_sku";
                column = "sku_code";
            }
            case "WAREHOUSE" -> {
                table = "mst_warehouse";
                column = "warehouse_code";
            }
            case "EMPLOYEE" -> {
                table = "mst_employee";
                column = "emp_code";
            }
            case "ACCOUNT" -> {
                table = "mst_account";
                column = "account_code";
            }
            case "PROJECT" -> {
                table = "mst_project";
                column = "project_code";
            }
            case "SKU_CATEGORY" -> {
                table = "mst_sku_category";
                column = "category_code";
            }
            default -> {
                return false;
            }
        }
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + table + " WHERE tenant_id = ? AND book_id = ? AND UPPER(" + column + ") = UPPER(?)",
                Integer.class, ctx.tenantId(), ctx.bookId(), code);
        return count != null && count > 0;
    }

    @Transactional
    public Map<String, Object> updateCodeRule(Long id, String codingMode, String prefix1Type, String prefix1Val,
                                              String prefix2Type, String prefix2Val, String prefix3Type, String prefix3Val,
                                              Integer seqLength, Integer seqStart, String resetCycle, String sepChar,
                                              Boolean autoFillGap) {
        TenantContext ctx = TenantContextHolder.require();
        SysCodeRule r = codeRuleMapper.selectOne(new LambdaQueryWrapper<SysCodeRule>()
                .eq(SysCodeRule::getBookId, ctx.bookId())
                .eq(SysCodeRule::getId, id));
        if (r == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "编码规则不存在");
        }
        if (codingMode != null && !codingMode.isBlank()) r.setCodingMode(codingMode);
        if (prefix1Type != null && !prefix1Type.isBlank()) r.setPrefix1Type(prefix1Type);
        if (prefix1Val != null) r.setPrefix1Val(prefix1Val.trim().toUpperCase());
        if (prefix2Type != null && !prefix2Type.isBlank()) r.setPrefix2Type(prefix2Type);
        if (prefix2Val != null) r.setPrefix2Val(prefix2Val);
        if (prefix3Type != null && !prefix3Type.isBlank()) r.setPrefix3Type(prefix3Type);
        if (prefix3Val != null) r.setPrefix3Val(prefix3Val);
        if (seqLength != null && seqLength >= 2 && seqLength <= 8) r.setSeqLength(seqLength);
        if (seqStart != null && seqStart >= 1) r.setSeqStart(seqStart);
        if (resetCycle != null && !resetCycle.isBlank()) r.setResetCycle(resetCycle);
        if (sepChar != null) r.setSepChar(sepChar);
        if (autoFillGap != null) r.setAutoFillGap(autoFillGap);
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
        seedEnums(ctx.tenantId(), ctx.bookId(), LocalDateTime.now(ZoneOffset.UTC));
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
            if (DocTypeCatalog.TYPE_CODE.equals(v.getTypeCode())) {
                fillDocTypeUsage(v);
            }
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
    public SysEnumType createEnumType(String typeCode, String typeName) {
        TenantContext ctx = TenantContextHolder.require();
        String code = typeCode.trim().toUpperCase();
        if (isPresetEnumType(code)) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "「" + code + "」是系统预置档案，不能当作用户档案新建");
        }
        Long dup = enumTypeMapper.selectCount(new LambdaQueryWrapper<SysEnumType>()
                .eq(SysEnumType::getBookId, ctx.bookId())
                .eq(SysEnumType::getTypeCode, code));
        if (dup != null && dup > 0) {
            throw new BizException(ErrorCode.ERR_UNIQUE_CONFLICT, "枚举档案编码已存在：" + code);
        }
        SysEnumType t = new SysEnumType();
        t.setTenantId(ctx.tenantId());
        t.setBookId(ctx.bookId());
        t.setTypeCode(code);
        t.setTypeName(typeName.trim());
        t.setIsPreset(false);
        t.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
        enumTypeMapper.insert(t);
        auditLogService.append("SYSTEM", "ENUM_TYPE_CREATE", "ENUM_TYPE", t.getId(), code, null, Map.of("typeName", t.getTypeName()));
        return t;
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
        String code = DocTypeCatalog.TYPE_CODE.equals(typeCode) ? itemCode.trim() : itemCode.trim().toUpperCase();
        if (DocTypeCatalog.TYPE_CODE.equals(typeCode) && DocTypeCatalog.byEnumCode(code) != null) {
            throw new BizException(ErrorCode.ERR_UNIQUE_CONFLICT, "系统预置单据类型已存在，不能重复新增：" + code);
        }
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
    public SysEnumValue updateEnumValue(Long id, String itemName, String status, Integer sortOrder) {
        TenantContext ctx = TenantContextHolder.require();
        SysEnumValue v = enumValueMapper.selectOne(new LambdaQueryWrapper<SysEnumValue>()
                .eq(SysEnumValue::getBookId, ctx.bookId())
                .eq(SysEnumValue::getId, id));
        if (v == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "枚举项不存在");
        }
        if (itemName != null && !itemName.isBlank()) v.setItemName(itemName.trim());
        if (status != null && !status.isBlank()) v.setStatus(status);
        if (sortOrder != null) v.setSortOrder(sortOrder);
        v.setUpdatedBy(ctx.memberId());
        v.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        enumValueMapper.updateById(v);
        auditLogService.append("SYSTEM", "ENUM_UPDATE", "ENUM", v.getId(), v.getTypeCode() + ":" + v.getItemCode(),
                null, Map.of("itemName", v.getItemName(), "status", v.getStatus()));
        return v;
    }

    @Transactional
    public SysEnumValue disableEnumValue(Long id) {
        return updateEnumValue(id, null, "DISABLED", null);
    }

    /**
     * 已接入的单据在新建和过账前调用。系统预置项停用后拦住新业务，已有单据保持原样，反审核不受影响。
     */
    public void assertDocTypeOpen(String internalDocType) {
        DocTypeCatalog.Entry entry = DocTypeCatalog.byInternal(internalDocType);
        if (entry == null || !entry.postingGate()) {
            return;
        }
        TenantContext ctx = TenantContextHolder.require();
        SysEnumValue value = findDocTypeValue(ctx.bookId(), entry.enumCode());
        if (value == null) {
            seedEnums(ctx.tenantId(), ctx.bookId(), LocalDateTime.now(ZoneOffset.UTC));
            value = findDocTypeValue(ctx.bookId(), entry.enumCode());
        }
        if (value != null && "DISABLED".equals(value.getStatus())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST,
                    entry.name() + "已在枚举档案「单据类型」中停用，不能再新建或过账");
        }
    }

    private SysEnumValue findDocTypeValue(Long bookId, String enumCode) {
        return enumValueMapper.selectOne(new LambdaQueryWrapper<SysEnumValue>()
                .eq(SysEnumValue::getBookId, bookId)
                .eq(SysEnumValue::getTypeCode, DocTypeCatalog.TYPE_CODE)
                .eq(SysEnumValue::getItemCode, enumCode)
                .last("LIMIT 1"));
    }

    private void fillDocTypeUsage(SysEnumValue value) {
        DocTypeCatalog.Entry entry = DocTypeCatalog.byEnumCode(value.getItemCode());
        if (entry == null) {
            value.setDirectionLabel("—");
            value.setPostingGate(false);
            value.setUsageNote("用户追加的枚举值只出现在下拉中，不会自动变成一张新单据。");
            return;
        }
        value.setDirectionLabel(switch (entry.direction()) {
            case "BLUE" -> "蓝单";
            case "RED" -> "红单";
            default -> "—";
        });
        value.setPostingGate(entry.postingGate());
        value.setUsageNote(entry.usage());
    }

    private boolean isPresetEnumType(String typeCode) {
        return DocTypeCatalog.TYPE_CODE.equals(typeCode)
                || "GENDER".equals(typeCode)
                || "PRICE_LEVEL".equals(typeCode)
                || "CUSTOMER_LEVEL".equals(typeCode)
                || "PAYMENT_TERM".equals(typeCode)
                || "ACCOUNT_TYPE".equals(typeCode)
                || "DELIVERY_METHOD".equals(typeCode)
                || "TAXPAYER_TYPE".equals(typeCode)
                || "CONTACT_WAY".equals(typeCode)
                || "PARTNER_NATURE".equals(typeCode)
                || "ADDRESS_TAG".equals(typeCode)
                || "AFTER_SALE_REASON".equals(typeCode)
                || "OTHER_IN_REASON".equals(typeCode)
                || "OTHER_OUT_REASON".equals(typeCode);
    }

    // ---------- 系统操作日志 SYS-32 ----------
    public PageResult<SysAuditLog> pageAuditLogs(int page, int size, String moduleCode, String keyword,
                                                 String actionCode, String operatorName,
                                                 LocalDate dateFrom, LocalDate dateTo) {
        TenantContext ctx = TenantContextHolder.require();
        LambdaQueryWrapper<SysAuditLog> qw = new LambdaQueryWrapper<SysAuditLog>()
                .eq(SysAuditLog::getBookId, ctx.bookId())
                .orderByDesc(SysAuditLog::getCreatedAt);
        if (moduleCode != null && !moduleCode.isBlank()) {
            qw.eq(SysAuditLog::getModuleCode, moduleCode);
        }
        if (actionCode != null && !actionCode.isBlank()) {
            qw.like(SysAuditLog::getActionCode, actionCode);
        }
        if (operatorName != null && !operatorName.isBlank()) {
            qw.like(SysAuditLog::getOperatorName, operatorName);
        }
        if (dateFrom != null) {
            qw.ge(SysAuditLog::getCreatedAt, dateFrom.atStartOfDay());
        }
        if (dateTo != null) {
            qw.le(SysAuditLog::getCreatedAt, dateTo.plusDays(1).atStartOfDay());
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
