package com.shengyitong.erp.system.controller;

import com.shengyitong.erp.common.api.ApiResponse;
import com.shengyitong.erp.common.api.PageResult;
import com.shengyitong.erp.common.audit.SysAuditLog;
import com.shengyitong.erp.system.entity.SysAuditSetting;
import com.shengyitong.erp.system.entity.SysBookOption;
import com.shengyitong.erp.system.entity.SysEnumType;
import com.shengyitong.erp.system.entity.SysEnumValue;
import com.shengyitong.erp.system.service.SystemConfigService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/system")
public class SystemConfigController {

    private final SystemConfigService configService;

    public SystemConfigController(SystemConfigService configService) {
        this.configService = configService;
    }

    public record UpdateOptionsReq(Map<String, String> options) {}
    public record UpdateAuditSettingsReq(List<Map<String, Object>> items) {}
    public record SaveTemplateReq(
            List<SystemConfigService.TemplateFieldUpdate> fields,
            String memoryConfigJson,
            String layoutConfigJson
    ) {}
    public record UpdateCodeRuleReq(
            Long id, String codingMode,
            String prefix1Type, String prefix1Val,
            String prefix2Type, String prefix2Val,
            String prefix3Type, String prefix3Val,
            Integer seqLength, Integer seqStart,
            String resetCycle, String sepChar, Boolean autoFillGap
    ) {}
    public record CreateEnumTypeReq(@NotBlank String typeCode, @NotBlank String typeName) {}
    public record CreateEnumReq(@NotBlank String typeCode, @NotBlank String itemCode, @NotBlank String itemName, Integer sortOrder) {}
    public record UpdateEnumReq(String itemName, String status, Integer sortOrder) {}

    @GetMapping("/options")
    @PreAuthorize("hasAuthority('system:option:view')")
    public ApiResponse<List<SysBookOption>> listOptions(@RequestParam(required = false) String group) {
        return ApiResponse.ok(configService.listOptions(group));
    }

    @PutMapping("/options")
    @PreAuthorize("hasAuthority('system:option:write')")
    public ApiResponse<List<SysBookOption>> updateOptions(@RequestBody UpdateOptionsReq req) {
        return ApiResponse.ok(configService.updateOptions(req.options() == null ? Map.of() : req.options()));
    }

    @GetMapping("/audit-settings")
    @PreAuthorize("hasAuthority('system:audit_setting:view')")
    public ApiResponse<List<SysAuditSetting>> listAuditSettings() {
        return ApiResponse.ok(configService.listAuditSettings());
    }

    @PutMapping("/audit-settings")
    @PreAuthorize("hasAuthority('system:audit_setting:write')")
    public ApiResponse<List<SysAuditSetting>> updateAuditSettings(@RequestBody UpdateAuditSettingsReq req) {
        return ApiResponse.ok(configService.updateAuditSettings(req.items() == null ? List.of() : req.items()));
    }

    @GetMapping("/doc-templates/catalog")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> getTemplateCatalog() {
        return ApiResponse.ok(configService.getTemplateCatalog());
    }

    @GetMapping("/doc-templates/{docType}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> getTemplate(@PathVariable String docType) {
        return ApiResponse.ok(configService.getActiveTemplate(docType));
    }

    @PutMapping("/doc-templates/{docType}")
    @PreAuthorize("hasAuthority('system:template:write')")
    public ApiResponse<Map<String, Object>> saveTemplate(@PathVariable String docType, @RequestBody SaveTemplateReq req) {
        return ApiResponse.ok(configService.saveTemplate(
                docType,
                req.fields() == null ? List.of() : req.fields(),
                req.memoryConfigJson(),
                req.layoutConfigJson()));
    }

    @PostMapping("/doc-templates/{docType}/reset")
    @PreAuthorize("hasAuthority('system:template:write')")
    public ApiResponse<Map<String, Object>> resetTemplate(@PathVariable String docType) {
        return ApiResponse.ok(configService.resetTemplate(docType));
    }

    @GetMapping("/code-rules")
    @PreAuthorize("hasAuthority('system:code_rule:view')")
    public ApiResponse<List<Map<String, Object>>> listCodeRules(@RequestParam(required = false) String category) {
        return ApiResponse.ok(configService.listCodeRules(category));
    }

    @GetMapping("/code-rules/next")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, String>> nextDocumentNo(
            @RequestParam(defaultValue = "DOCUMENT") String category,
            @RequestParam String type,
            @RequestParam(defaultValue = "true") boolean take,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate bizDate) {
        return ApiResponse.ok(configService.reserveCode(category, type, bizDate, take));
    }

    @PutMapping("/code-rules")
    @PreAuthorize("hasAuthority('system:code_rule:write')")
    public ApiResponse<Map<String, Object>> updateCodeRule(@RequestBody UpdateCodeRuleReq req) {
        return ApiResponse.ok(configService.updateCodeRule(
                req.id(), req.codingMode(),
                req.prefix1Type(), req.prefix1Val(),
                req.prefix2Type(), req.prefix2Val(),
                req.prefix3Type(), req.prefix3Val(),
                req.seqLength(), req.seqStart(),
                req.resetCycle(), req.sepChar(), req.autoFillGap()
        ));
    }

    @GetMapping("/enums")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<Map<String, Object>>> listEnums(@RequestParam(required = false) String typeCode) {
        return ApiResponse.ok(configService.listEnums(typeCode));
    }

    @PostMapping("/enum-types")
    @PreAuthorize("hasAuthority('system:enum:write')")
    public ApiResponse<SysEnumType> createEnumType(@Valid @RequestBody CreateEnumTypeReq req) {
        return ApiResponse.ok(configService.createEnumType(req.typeCode(), req.typeName()));
    }

    @PostMapping("/enums")
    @PreAuthorize("hasAuthority('system:enum:write')")
    public ApiResponse<SysEnumValue> createEnum(@Valid @RequestBody CreateEnumReq req) {
        return ApiResponse.ok(configService.createEnumValue(req.typeCode(), req.itemCode(), req.itemName(), req.sortOrder()));
    }

    @PutMapping("/enums/{id}")
    @PreAuthorize("hasAuthority('system:enum:write')")
    public ApiResponse<SysEnumValue> updateEnum(@PathVariable Long id, @RequestBody UpdateEnumReq req) {
        return ApiResponse.ok(configService.updateEnumValue(id, req.itemName(), req.status(), req.sortOrder()));
    }

    @PostMapping("/enums/{id}/disable")
    @PreAuthorize("hasAuthority('system:enum:write')")
    public ApiResponse<SysEnumValue> disableEnum(@PathVariable Long id) {
        return ApiResponse.ok(configService.disableEnumValue(id));
    }

    @GetMapping("/audit-logs")
    @PreAuthorize("hasAuthority('system:audit_log:view')")
    public ApiResponse<PageResult<SysAuditLog>> pageAuditLogs(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String moduleCode,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String actionCode,
            @RequestParam(required = false) String operatorName,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo) {
        return ApiResponse.ok(configService.pageAuditLogs(page, size, moduleCode, keyword, actionCode, operatorName, dateFrom, dateTo));
    }
}
