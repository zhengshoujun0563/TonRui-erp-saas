package com.shengyitong.erp.platform.controller;

import com.shengyitong.erp.common.api.ApiResponse;
import com.shengyitong.erp.platform.entity.SysLoginTimeRule;
import com.shengyitong.erp.platform.service.PermissionCatalog;
import com.shengyitong.erp.platform.service.RbacService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/system")
public class RbacSecurityController {

    private final RbacService rbacService;
    private final TenantAdminService tenantAdminService;

    public RbacSecurityController(RbacService rbacService, TenantAdminService tenantAdminService) {
        this.rbacService = rbacService;
        this.tenantAdminService = tenantAdminService;
    }

    public record CreateRoleReq(@NotBlank String roleCode, @NotBlank String roleName, List<String> permCodes, Map<String, Boolean> fieldPerms) {}
    public record UpdateRoleReq(String roleName, List<String> permCodes, Map<String, Boolean> fieldPerms, List<Map<String, Object>> dataScopes) {}
    public record CreateMemberReq(@NotBlank String username, @NotBlank String displayName, String mobile, @NotBlank String password, Long employeeId, List<Long> roleIds) {}
    public record AssignRolesReq(List<Long> roleIds, List<Map<String, Object>> dataScopes, Map<String, Boolean> fieldPerms) {}
    public record SecurityLoginReq(Boolean enabled, String weekdaysMask, String startTime, String endTime, String applyMode, Integer sessionTimeoutMin) {}

    @GetMapping("/permissions/catalog")
    @PreAuthorize("hasAuthority('system:role:view')")
    public ApiResponse<List<Map<String, String>>> catalog() {
        return ApiResponse.ok(PermissionCatalog.groupedCatalog());
    }

    @GetMapping("/roles")
    @PreAuthorize("hasAuthority('system:role:view')")
    public ApiResponse<List<Map<String, Object>>> listRoles() {
        return ApiResponse.ok(rbacService.listRoles());
    }

    @PostMapping("/roles")
    @PreAuthorize("hasAuthority('system:role:write')")
    public ApiResponse<Map<String, Object>> createRole(@Valid @RequestBody CreateRoleReq req) {
        return ApiResponse.ok(rbacService.createRole(req.roleCode(), req.roleName(), req.permCodes(), req.fieldPerms()));
    }

    @PutMapping("/roles/{id}")
    @PreAuthorize("hasAuthority('system:role:write')")
    public ApiResponse<Map<String, Object>> updateRole(@PathVariable Long id, @RequestBody UpdateRoleReq req) {
        return ApiResponse.ok(rbacService.updateRole(id, req.roleName(), req.permCodes(), req.fieldPerms(), req.dataScopes()));
    }

    @GetMapping("/members")
    @PreAuthorize("hasAuthority('system:role:view')")
    public ApiResponse<Map<String, Object>> listMembers() {
        return ApiResponse.ok(rbacService.listMembersAndSeats());
    }

    @PostMapping("/members")
    @PreAuthorize("hasAuthority('system:role:write')")
    public ApiResponse<Map<String, Object>> createMember(@Valid @RequestBody CreateMemberReq req) {
        return ApiResponse.ok(rbacService.createTenantMember(
                req.username(), req.displayName(), req.mobile(), req.password(), req.employeeId(), req.roleIds()
        ));
    }

    @PutMapping("/members/{memberId}/roles")
    @PreAuthorize("hasAuthority('system:role:write')")
    public ApiResponse<Map<String, Object>> assignMemberRoles(@PathVariable Long memberId, @RequestBody AssignRolesReq req) {
        return ApiResponse.ok(rbacService.assignMemberAuthorization(memberId, req.roleIds(), req.dataScopes(), req.fieldPerms()));
    }

    @GetMapping("/permissions/query")
    @PreAuthorize("hasAuthority('system:role:view')")
    public ApiResponse<Map<String, Object>> queryPermissions(@RequestParam(defaultValue = "MEMBER") String dimension,
                                                             @RequestParam Long targetId) {
        return ApiResponse.ok(rbacService.queryPermissions(dimension, targetId));
    }

    @GetMapping("/security-login")
    @PreAuthorize("hasAuthority('system:security:view')")
    public ApiResponse<SysLoginTimeRule> getSecurityLogin() {
        return ApiResponse.ok(tenantAdminService.getSecurityLoginRule());
    }

    @PutMapping("/security-login")
    @PreAuthorize("hasAuthority('system:security:write')")
    public ApiResponse<SysLoginTimeRule> updateSecurityLogin(@RequestBody SecurityLoginReq req) {
        return ApiResponse.ok(tenantAdminService.updateSecurityLoginRule(
                req.enabled(), req.weekdaysMask(), req.startTime(), req.endTime(), req.applyMode(), req.sessionTimeoutMin()
        ));
    }
}
