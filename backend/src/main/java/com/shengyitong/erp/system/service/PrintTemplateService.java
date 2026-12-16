package com.shengyitong.erp.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import tools.jackson.databind.ObjectMapper;
import com.shengyitong.erp.common.api.BizException;
import com.shengyitong.erp.common.api.ErrorCode;
import com.shengyitong.erp.common.audit.AuditLogService;
import com.shengyitong.erp.common.context.TenantContext;
import com.shengyitong.erp.common.context.TenantContextHolder;
import com.shengyitong.erp.system.entity.SysDocTemplateField;
import com.shengyitong.erp.system.entity.SysPrintTemplate;
import com.shengyitong.erp.system.mapper.SysPrintTemplateMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

/**
 * 单据打印模板管理服务（支持多模板、A4/A5/二等分/三等分/80mm小票纸型及 JSON 可视化排版）
 */
@Service
public class PrintTemplateService {

    public static final List<Map<String, Object>> PAPER_PRESETS = List.of(
            Map.of("code", "A4", "label", "A4 标准纸 (210 × 297mm)", "widthMm", 210, "heightMm", 297, "orientation", "PORTRAIT"),
            Map.of("code", "A5", "label", "A5 纸 (210 × 148mm)", "widthMm", 210, "heightMm", 148, "orientation", "LANDSCAPE"),
            Map.of("code", "HALF_A4", "label", "二等分针式联单 (241 × 140mm)", "widthMm", 241, "heightMm", 140, "orientation", "LANDSCAPE"),
            Map.of("code", "THIRD_A4", "label", "三等分针式联单 (241 × 93mm)", "widthMm", 241, "heightMm", 93, "orientation", "LANDSCAPE"),
            Map.of("code", "RECEIPT_80", "label", "80mm 热敏小票 (80 × 200mm)", "widthMm", 80, "heightMm", 200, "orientation", "PORTRAIT"),
            Map.of("code", "CUSTOM", "label", "自定义尺寸", "widthMm", 210, "heightMm", 140, "orientation", "LANDSCAPE")
    );

    private final SysPrintTemplateMapper printTemplateMapper;
    private final SystemConfigService systemConfigService;
    private final AuditLogService auditLogService;
    private final ObjectMapper objectMapper;

    public PrintTemplateService(SysPrintTemplateMapper printTemplateMapper,
                                SystemConfigService systemConfigService,
                                AuditLogService auditLogService,
                                ObjectMapper objectMapper) {
        this.printTemplateMapper = printTemplateMapper;
        this.systemConfigService = systemConfigService;
        this.auditLogService = auditLogService;
        this.objectMapper = objectMapper;
    }

    public Map<String, Object> getCatalog() {
        List<Map<String, Object>> groups = new ArrayList<>();
        for (DocTemplateCatalog.DocGroup g : DocTemplateCatalog.tree()) {
            // 打印模板聚焦业务单据（排除基础档案分组）
            if ("MASTER".equals(g.groupCode()) || "BASIC".equals(g.groupCode())) continue;
            List<Map<String, Object>> items = new ArrayList<>();
            for (DocTemplateCatalog.DocItem m : g.items()) {
                items.add(Map.of("docType", m.code(), "label", m.label()));
            }
            groups.add(Map.of("code", g.groupCode(), "label", g.groupName(), "items", items));
        }
        return Map.of("groups", groups, "papers", PAPER_PRESETS);
    }

    @Transactional
    public List<SysPrintTemplate> listByDocType(String docType) {
        TenantContext ctx = TenantContextHolder.require();
        String normDoc = docType == null ? "INV_OTHER_IN" : docType.trim().toUpperCase(Locale.ROOT);
        List<SysPrintTemplate> list = printTemplateMapper.selectList(new LambdaQueryWrapper<SysPrintTemplate>()
                .eq(SysPrintTemplate::getTenantId, ctx.tenantId())
                .eq(SysPrintTemplate::getBookId, ctx.bookId())
                .eq(SysPrintTemplate::getDocType, normDoc)
                .orderByDesc(SysPrintTemplate::getIsDefault)
                .orderByAsc(SysPrintTemplate::getId));
        if (list.isEmpty()) {
            list = seedDefaultPrintTemplates(ctx, normDoc);
        }
        return list;
    }

    @Transactional
    public SysPrintTemplate create(String docType, String templateName, String paperType, String orientation,
                                   BigDecimal widthMm, BigDecimal heightMm,
                                   BigDecimal marginTopMm, BigDecimal marginBottomMm,
                                   BigDecimal marginLeftMm, BigDecimal marginRightMm,
                                   Boolean isDefault, String designJson) {
        TenantContext ctx = TenantContextHolder.require();
        String normDoc = docType.trim().toUpperCase(Locale.ROOT);
        String name = templateName == null || templateName.isBlank() ? "自定义打印模板" : templateName.trim();
        String pType = paperType == null || paperType.isBlank() ? "A4" : paperType.trim().toUpperCase(Locale.ROOT);
        String orient = orientation == null || orientation.isBlank() ? "PORTRAIT" : orientation.trim().toUpperCase(Locale.ROOT);

        if (Boolean.TRUE.equals(isDefault)) {
            clearDefault(ctx, normDoc);
        }

        String finalDesign = (designJson != null && !designJson.isBlank())
                ? designJson
                : buildDefaultDesignJson(normDoc, "HALF_A4".equals(pType) || "THIRD_A4".equals(pType));

        Instant now = Instant.now();
        SysPrintTemplate tpl = new SysPrintTemplate();
        tpl.setId(IdWorker.getId());
        tpl.setTenantId(ctx.tenantId());
        tpl.setBookId(ctx.bookId());
        tpl.setDocType(normDoc);
        tpl.setTemplateName(name);
        tpl.setPaperType(pType);
        tpl.setOrientation(orient);
        tpl.setPaperWidthMm(widthMm != null ? widthMm : new BigDecimal("210.00"));
        tpl.setPaperHeightMm(heightMm != null ? heightMm : new BigDecimal("297.00"));
        tpl.setMarginTopMm(marginTopMm != null ? marginTopMm : new BigDecimal("10.00"));
        tpl.setMarginBottomMm(marginBottomMm != null ? marginBottomMm : new BigDecimal("10.00"));
        tpl.setMarginLeftMm(marginLeftMm != null ? marginLeftMm : new BigDecimal("10.00"));
        tpl.setMarginRightMm(marginRightMm != null ? marginRightMm : new BigDecimal("10.00"));
        tpl.setIsDefault(Boolean.TRUE.equals(isDefault));
        tpl.setIsSystem(false);
        tpl.setDesignJson(finalDesign);
        tpl.setVersion(1);
        tpl.setCreatedBy(ctx.userId());
        tpl.setCreatedAt(now);
        tpl.setUpdatedBy(ctx.userId());
        tpl.setUpdatedAt(now);
        printTemplateMapper.insert(tpl);

        auditLogService.append("SYSTEM_PRINT_TEMPLATE", "CREATE", "SYS_PRINT_TEMPLATE", tpl.getId(),
                normDoc, null, tpl);
        return tpl;
    }

    @Transactional
    public SysPrintTemplate update(Long id, String templateName, String paperType, String orientation,
                                   BigDecimal widthMm, BigDecimal heightMm,
                                   BigDecimal marginTopMm, BigDecimal marginBottomMm,
                                   BigDecimal marginLeftMm, BigDecimal marginRightMm,
                                   Boolean isDefault, String designJson) {
        TenantContext ctx = TenantContextHolder.require();
        SysPrintTemplate tpl = requireOwned(ctx, id);
        if (templateName != null && !templateName.isBlank()) tpl.setTemplateName(templateName.trim());
        if (paperType != null && !paperType.isBlank()) tpl.setPaperType(paperType.trim().toUpperCase(Locale.ROOT));
        if (orientation != null && !orientation.isBlank()) tpl.setOrientation(orientation.trim().toUpperCase(Locale.ROOT));
        if (widthMm != null) tpl.setPaperWidthMm(widthMm);
        if (heightMm != null) tpl.setPaperHeightMm(heightMm);
        if (marginTopMm != null) tpl.setMarginTopMm(marginTopMm);
        if (marginBottomMm != null) tpl.setMarginBottomMm(marginBottomMm);
        if (marginLeftMm != null) tpl.setMarginLeftMm(marginLeftMm);
        if (marginRightMm != null) tpl.setMarginRightMm(marginRightMm);
        if (designJson != null && !designJson.isBlank()) tpl.setDesignJson(designJson);
        if (Boolean.TRUE.equals(isDefault)) {
            clearDefault(ctx, tpl.getDocType());
            tpl.setIsDefault(true);
        }
        tpl.setVersion((tpl.getVersion() == null ? 1 : tpl.getVersion()) + 1);
        tpl.setUpdatedBy(ctx.userId());
        tpl.setUpdatedAt(Instant.now());
        printTemplateMapper.updateById(tpl);

        auditLogService.append("SYSTEM_PRINT_TEMPLATE", "UPDATE", "SYS_PRINT_TEMPLATE", tpl.getId(),
                tpl.getDocType(), null, tpl);
        return tpl;
    }

    @Transactional
    public SysPrintTemplate setDefault(Long id) {
        TenantContext ctx = TenantContextHolder.require();
        SysPrintTemplate tpl = requireOwned(ctx, id);
        clearDefault(ctx, tpl.getDocType());
        tpl.setIsDefault(true);
        tpl.setUpdatedBy(ctx.userId());
        tpl.setUpdatedAt(Instant.now());
        printTemplateMapper.updateById(tpl);
        auditLogService.append("SYSTEM_PRINT_TEMPLATE", "SET_DEFAULT", "SYS_PRINT_TEMPLATE", tpl.getId(),
                tpl.getDocType(), null, tpl);
        return tpl;
    }

    @Transactional
    public void delete(Long id) {
        TenantContext ctx = TenantContextHolder.require();
        SysPrintTemplate tpl = requireOwned(ctx, id);
        long total = printTemplateMapper.selectCount(new LambdaQueryWrapper<SysPrintTemplate>()
                .eq(SysPrintTemplate::getTenantId, ctx.tenantId())
                .eq(SysPrintTemplate::getBookId, ctx.bookId())
                .eq(SysPrintTemplate::getDocType, tpl.getDocType()));
        if (total <= 1) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "至少保留 1 套打印模板，不能删除最后一套");
        }
        if (Boolean.TRUE.equals(tpl.getIsSystem())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "系统预置打印模板禁止删除，可直接编辑或复制新模板");
        }
        printTemplateMapper.deleteById(id);
        if (Boolean.TRUE.equals(tpl.getIsDefault())) {
            SysPrintTemplate first = printTemplateMapper.selectOne(new LambdaQueryWrapper<SysPrintTemplate>()
                    .eq(SysPrintTemplate::getTenantId, ctx.tenantId())
                    .eq(SysPrintTemplate::getBookId, ctx.bookId())
                    .eq(SysPrintTemplate::getDocType, tpl.getDocType())
                    .orderByAsc(SysPrintTemplate::getId)
                    .last("LIMIT 1"));
            if (first != null) {
                first.setIsDefault(true);
                printTemplateMapper.updateById(first);
            }
        }
        auditLogService.append("SYSTEM_PRINT_TEMPLATE", "DELETE", "SYS_PRINT_TEMPLATE", tpl.getId(),
                tpl.getDocType(), tpl, null);
    }

    private SysPrintTemplate requireOwned(TenantContext ctx, Long id) {
        SysPrintTemplate tpl = printTemplateMapper.selectOne(new LambdaQueryWrapper<SysPrintTemplate>()
                .eq(SysPrintTemplate::getTenantId, ctx.tenantId())
                .eq(SysPrintTemplate::getBookId, ctx.bookId())
                .eq(SysPrintTemplate::getId, id));
        if (tpl == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "打印模板不存在");
        }
        return tpl;
    }

    private void clearDefault(TenantContext ctx, String docType) {
        printTemplateMapper.update(null, new LambdaUpdateWrapper<SysPrintTemplate>()
                .eq(SysPrintTemplate::getTenantId, ctx.tenantId())
                .eq(SysPrintTemplate::getBookId, ctx.bookId())
                .eq(SysPrintTemplate::getDocType, docType)
                .set(SysPrintTemplate::getIsDefault, false));
    }

    private List<SysPrintTemplate> seedDefaultPrintTemplates(TenantContext ctx, String docType) {
        Instant now = Instant.now();
        String a4Json = buildDefaultDesignJson(docType, false);
        String halfJson = buildDefaultDesignJson(docType, true);

        SysPrintTemplate a4 = new SysPrintTemplate();
        a4.setId(IdWorker.getId());
        a4.setTenantId(ctx.tenantId());
        a4.setBookId(ctx.bookId());
        a4.setDocType(docType);
        a4.setTemplateName("系统标准 A4 打印模板");
        a4.setPaperType("A4");
        a4.setOrientation("PORTRAIT");
        a4.setPaperWidthMm(new BigDecimal("210.00"));
        a4.setPaperHeightMm(new BigDecimal("297.00"));
        a4.setMarginTopMm(new BigDecimal("12.00"));
        a4.setMarginBottomMm(new BigDecimal("12.00"));
        a4.setMarginLeftMm(new BigDecimal("12.00"));
        a4.setMarginRightMm(new BigDecimal("12.00"));
        a4.setIsDefault(true);
        a4.setIsSystem(true);
        a4.setDesignJson(a4Json);
        a4.setVersion(1);
        a4.setCreatedBy(ctx.userId());
        a4.setCreatedAt(now);
        a4.setUpdatedBy(ctx.userId());
        a4.setUpdatedAt(now);
        printTemplateMapper.insert(a4);

        SysPrintTemplate half = new SysPrintTemplate();
        half.setId(IdWorker.getId());
        half.setTenantId(ctx.tenantId());
        half.setBookId(ctx.bookId());
        half.setDocType(docType);
        half.setTemplateName("针式二等分联单模板 (241×140mm)");
        half.setPaperType("HALF_A4");
        half.setOrientation("LANDSCAPE");
        half.setPaperWidthMm(new BigDecimal("241.00"));
        half.setPaperHeightMm(new BigDecimal("140.00"));
        half.setMarginTopMm(new BigDecimal("8.00"));
        half.setMarginBottomMm(new BigDecimal("8.00"));
        half.setMarginLeftMm(new BigDecimal("10.00"));
        half.setMarginRightMm(new BigDecimal("10.00"));
        half.setIsDefault(false);
        half.setIsSystem(true);
        half.setDesignJson(halfJson);
        half.setVersion(1);
        half.setCreatedBy(ctx.userId());
        half.setCreatedAt(now);
        half.setUpdatedBy(ctx.userId());
        half.setUpdatedAt(now);
        printTemplateMapper.insert(half);

        return List.of(a4, half);
    }

    @SuppressWarnings("unchecked")
    private String buildDefaultDesignJson(String docType, boolean compact) {
        String docLabel = docType;
        for (DocTemplateCatalog.DocGroup g : DocTemplateCatalog.tree()) {
            for (DocTemplateCatalog.DocItem it : g.items()) {
                if (it.code().equals(docType)) {
                    docLabel = it.label();
                    break;
                }
            }
        }
        Map<String, Object> active = systemConfigService.getActiveTemplate(docType);
        List<SysDocTemplateField> fields = (List<SysDocTemplateField>) active.getOrDefault("fields", List.of());

        List<Map<String, Object>> headerFields = new ArrayList<>();
        List<Map<String, Object>> bodyColumns = new ArrayList<>();
        List<Map<String, Object>> footerFields = new ArrayList<>();

        for (SysDocTemplateField f : fields) {
            if ("HEADER".equals(f.getSection())) {
                headerFields.add(new LinkedHashMap<>(Map.of(
                        "fieldKey", f.getFieldKey(),
                        "label", f.getPrintName() != null && !f.getPrintName().isBlank() ? f.getPrintName() : f.getDisplayName(),
                        "visible", Boolean.TRUE.equals(f.getVisible())
                )));
            } else if ("BODY".equals(f.getSection())) {
                String align = "DECIMAL".equals(f.getDataType()) ? "right" : "left";
                bodyColumns.add(new LinkedHashMap<>(Map.of(
                        "fieldKey", f.getFieldKey(),
                        "label", f.getPrintName() != null && !f.getPrintName().isBlank() ? f.getPrintName() : f.getDisplayName(),
                        "visible", Boolean.TRUE.equals(f.getVisible()),
                        "width", f.getColWidth() != null ? f.getColWidth() : 110,
                        "align", align,
                        "showSum", Boolean.TRUE.equals(f.getShowSum())
                )));
            } else if ("FOOTER".equals(f.getSection())) {
                footerFields.add(new LinkedHashMap<>(Map.of(
                        "fieldKey", f.getFieldKey(),
                        "label", f.getPrintName() != null && !f.getPrintName().isBlank() ? f.getPrintName() : f.getDisplayName(),
                        "visible", Boolean.TRUE.equals(f.getVisible())
                )));
            }
        }
        // 默认附带商贸签收联常用签字栏
        footerFields.add(new LinkedHashMap<>(Map.of("fieldKey", "signReceiver", "label", "经办/签收人", "visible", true)));

        Map<String, Object> design = new LinkedHashMap<>();
        design.put("showCompanyName", true);
        design.put("titleText", docLabel);
        design.put("titleFontSize", compact ? 16 : 20);
        design.put("fontSize", compact ? 11 : 12);
        design.put("headerCols", 3);
        design.put("showSeq", true);
        design.put("showTableBorder", true);
        design.put("showSummaryRow", true);
        design.put("showAmountChinese", true);
        design.put("minBodyRows", compact ? 5 : 8);
        design.put("showPageNumber", true);
        design.put("showPrintTime", true);
        design.put("footerNote", "注：请当面核对商品名称、规格、数量及金额，签字确认后生效。");
        design.put("watermarkText", "");
        design.put("headerFields", headerFields);
        design.put("bodyColumns", bodyColumns);
        design.put("footerFields", footerFields);
        try {
            return objectMapper.writeValueAsString(design);
        } catch (Exception e) {
            throw new BizException(ErrorCode.ERR_INTERNAL, "序列化默认打印模板失败");
        }
    }
}
