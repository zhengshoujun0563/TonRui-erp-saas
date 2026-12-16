package com.shengyitong.erp.system.controller;

import com.shengyitong.erp.common.api.ApiResponse;
import com.shengyitong.erp.system.entity.SysCustomField;
import com.shengyitong.erp.system.service.CustomFieldService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/system/custom-fields")
public class CustomFieldController {

    private final CustomFieldService customFieldService;

    public CustomFieldController(CustomFieldService customFieldService) {
        this.customFieldService = customFieldService;
    }

    public record CreateCustomFieldReq(
            @NotBlank String entityType,
            String fieldKey,
            @NotBlank String fieldLabel,
            @NotBlank String dataType,
            String enumTypeCode,
            String defaultValue,
            Boolean required,
            Boolean showInList,
            Boolean searchable,
            String placeholder,
            Integer sortOrder
    ) {}

    public record UpdateCustomFieldReq(
            String fieldLabel,
            String dataType,
            String enumTypeCode,
            String defaultValue,
            Boolean required,
            Boolean showInList,
            Boolean searchable,
            String placeholder,
            String status,
            Integer sortOrder
    ) {}

    @GetMapping("/catalog")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> catalog() {
        return ApiResponse.ok(customFieldService.getCatalogWithCounts());
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<SysCustomField>> list(
            @RequestParam(required = false) String entityType,
            @RequestParam(defaultValue = "false") boolean onlyEnabled) {
        return ApiResponse.ok(customFieldService.list(entityType, onlyEnabled));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('system:template:write')")
    public ApiResponse<SysCustomField> create(@Valid @RequestBody CreateCustomFieldReq req) {
        return ApiResponse.ok(customFieldService.create(
                req.entityType(), req.fieldKey(), req.fieldLabel(), req.dataType(),
                req.enumTypeCode(), req.defaultValue(), req.required(),
                req.showInList(), req.searchable(), req.placeholder(), req.sortOrder()
        ));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('system:template:write')")
    public ApiResponse<SysCustomField> update(@PathVariable Long id, @RequestBody UpdateCustomFieldReq req) {
        return ApiResponse.ok(customFieldService.update(
                id, req.fieldLabel(), req.dataType(), req.enumTypeCode(),
                req.defaultValue(), req.required(), req.showInList(),
                req.searchable(), req.placeholder(), req.status(), req.sortOrder()
        ));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('system:template:write')")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        customFieldService.delete(id);
        return ApiResponse.ok(null);
    }
}
