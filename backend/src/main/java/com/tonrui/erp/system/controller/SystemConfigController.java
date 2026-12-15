package com.tonrui.erp.system.controller;

import com.tonrui.erp.common.api.ApiResponse;
import com.tonrui.erp.common.api.PageResult;
import com.tonrui.erp.common.audit.SysAuditLog;
import com.tonrui.erp.system.entity.SysAuditSetting;
import com.tonrui.erp.system.entity.SysBookOption;
import com.tonrui.erp.system.entity.SysEnumValue;
import com.tonrui.erp.system.service.SystemConfigService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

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
    public record SaveTemplateReq(List<SystemConfigService.TemplateFieldUpdate> fields) {}
    public record UpdateCodeRuleReq(Long id, String codingMode, String prefix1Val, String prefix2Type,
                                    String prefix2Val, Integer seqLength, String resetCycle, String sepChar) {}
    public record CreateEnumReq(@NotBlank String typeCode, @NotBlank String itemCode, @NotBlank String itemName, Integer sortOrder) {}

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

    @GetMapping("/doc-templates/{docType}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> getTemplate(@PathVariable String docType) {
        return ApiResponse.ok(configService.getActiveTemplate(docType));
    }

    @PutMapping("/doc-templates/{docType}")
    @PreAuthorize("hasAuthority('system:template:write')")
    public ApiResponse<Map<String, Object>> saveTemplate(@PathVariable String docType, @RequestBody SaveTemplateReq req) {
        return ApiResponse.ok(configService.saveTemplate(docType, req.fields() == null ? List.of() : req.fields()));
    }

    @GetMapping("/code-rules")
    @PreAuthorize("hasAuthority('system:code_rule:view')")
    public ApiResponse<List<Map<String, Object>>> listCodeRules() {
        return ApiResponse.ok(configService.listCodeRules());
    }

    @PutMapping("/code-rules")
    @PreAuthorize("hasAuthority('system:code_rule:write')")
    public ApiResponse<Map<String, Object>> updateCodeRule(@RequestBody UpdateCodeRuleReq req) {
        return ApiResponse.ok(configService.updateCodeRule(
                req.id(), req.codingMode(), req.prefix1Val(), req.prefix2Type(),
                req.prefix2Val(), req.seqLength(), req.resetCycle(), req.sepChar()
        ));
    }

    @GetMapping("/enums")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<Map<String, Object>>> listEnums(@RequestParam(required = false) String typeCode) {
        return ApiResponse.ok(configService.listEnums(typeCode));
    }

    @PostMapping("/enums")
    @PreAuthorize("hasAuthority('system:enum:write')")
    public ApiResponse<SysEnumValue> createEnum(@Valid @RequestBody CreateEnumReq req) {
        return ApiResponse.ok(configService.createEnumValue(req.typeCode(), req.itemCode(), req.itemName(), req.sortOrder()));
    }

    @PostMapping("/enums/{id}/disable")
    @PreAuthorize("hasAuthority('system:enum:write')")
    public ApiResponse<SysEnumValue> disableEnum(@PathVariable Long id) {
        return ApiResponse.ok(configService.disableEnumValue(id));
    }

    @GetMapping("/audit-logs")
    @PreAuthorize("hasAuthority('system:audit_log:view')")
    public ApiResponse<PageResult<SysAuditLog>> pageAuditLogs(@RequestParam(defaultValue = "1") int page,
                                                              @RequestParam(defaultValue = "20") int size,
                                                              @RequestParam(required = false) String moduleCode,
                                                              @RequestParam(required = false) String keyword) {
        return ApiResponse.ok(configService.pageAuditLogs(page, size, moduleCode, keyword));
    }
}
