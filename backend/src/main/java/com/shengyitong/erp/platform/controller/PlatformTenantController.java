package com.shengyitong.erp.platform.controller;

import com.shengyitong.erp.common.api.ApiResponse;
import com.shengyitong.erp.platform.service.TenantAdminService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/platform/tenants")
public class PlatformTenantController {

    private final TenantAdminService tenantAdminService;

    public PlatformTenantController(TenantAdminService tenantAdminService) {
        this.tenantAdminService = tenantAdminService;
    }

    public record CreateTenantReq(
            @NotBlank String tenantCode,
            @NotBlank String tenantName,
            String taxpayerType,
            String planCode,
            Integer maxSeats,
            LocalDateTime expireAt,
            @NotBlank String ownerUsername,
            String ownerDisplayName,
            @NotBlank String ownerPassword
    ) {}

    public record UpdateTenantReq(String status, Integer maxSeats, String planCode) {}

    @GetMapping
    @PreAuthorize("hasAuthority('platform:tenant:manage')")
    public ApiResponse<List<Map<String, Object>>> list() {
        return ApiResponse.ok(tenantAdminService.listTenants());
    }

    @PostMapping
    @PreAuthorize("hasAuthority('platform:tenant:manage')")
    public ApiResponse<Map<String, Object>> create(@Valid @RequestBody CreateTenantReq req) {
        return ApiResponse.ok(tenantAdminService.provisionTenant(
                req.tenantCode(), req.tenantName(), req.taxpayerType(), req.planCode(),
                req.maxSeats(), req.expireAt(), req.ownerUsername(), req.ownerDisplayName(), req.ownerPassword()
        ));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('platform:tenant:manage')")
    public ApiResponse<Map<String, Object>> update(@PathVariable Long id, @RequestBody UpdateTenantReq req) {
        return ApiResponse.ok(tenantAdminService.updateTenant(id, req.status(), req.maxSeats(), req.planCode()));
    }
}
