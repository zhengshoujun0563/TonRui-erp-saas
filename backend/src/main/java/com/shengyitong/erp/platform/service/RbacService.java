package com.shengyitong.erp.platform.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.shengyitong.erp.common.api.BizException;
import com.shengyitong.erp.common.api.ErrorCode;
import com.shengyitong.erp.common.audit.AuditLogService;
import com.shengyitong.erp.common.config.SessionRevocationService;
import com.shengyitong.erp.common.context.TenantContext;
import com.shengyitong.erp.common.context.TenantContextHolder;
import com.shengyitong.erp.platform.entity.PltTenant;
import com.shengyitong.erp.platform.entity.PltUser;
import com.shengyitong.erp.platform.entity.SysMemberDataScope;
import com.shengyitong.erp.platform.entity.SysMemberFieldPerm;
import com.shengyitong.erp.platform.entity.SysMemberRole;
import com.shengyitong.erp.platform.entity.SysRole;
import com.shengyitong.erp.platform.entity.SysRolePermission;
import com.shengyitong.erp.platform.entity.SysTenantMember;
import com.shengyitong.erp.platform.mapper.PltTenantMapper;
import com.shengyitong.erp.platform.mapper.PltUserMapper;
import com.shengyitong.erp.platform.mapper.SysMemberDataScopeMapper;
import com.shengyitong.erp.platform.mapper.SysMemberFieldPermMapper;
import com.shengyitong.erp.platform.mapper.SysMemberRoleMapper;
import com.shengyitong.erp.platform.mapper.SysRoleMapper;
import com.shengyitong.erp.platform.mapper.SysRolePermissionMapper;
import com.shengyitong.erp.platform.mapper.SysTenantMemberMapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * RBAC 四维权限服务（SYS-05 / SYS-06 / BR-SYS-003）。
 * 1) 预置老板角色不可修改；
 * 2) 禁止撤销企业最后一个老板角色；
 * 3) 角色或成员授权变更后立即吊销在线会话。
 */
@Service
public class RbacService {

    private final SysRoleMapper roleMapper;
    private final SysRolePermissionMapper rolePermMapper;
    private final SysMemberRoleMapper memberRoleMapper;
    private final SysMemberDataScopeMapper dataScopeMapper;
    private final SysMemberFieldPermMapper fieldPermMapper;
    private final SysTenantMemberMapper memberMapper;
    private final PltUserMapper userMapper;
    private final PltTenantMapper tenantMapper;
    private final PasswordEncoder passwordEncoder;
    private final SessionRevocationService revocationService;
    private final AuditLogService auditLogService;
    private final ObjectMapper objectMapper;
    private final DataScopeService dataScopeService;

    public RbacService(SysRoleMapper roleMapper,
                       SysRolePermissionMapper rolePermMapper,
                       SysMemberRoleMapper memberRoleMapper,
                       SysMemberDataScopeMapper dataScopeMapper,
                       SysMemberFieldPermMapper fieldPermMapper,
                       SysTenantMemberMapper memberMapper,
                       PltUserMapper userMapper,
                       PltTenantMapper tenantMapper,
                       PasswordEncoder passwordEncoder,
                       SessionRevocationService revocationService,
                       AuditLogService auditLogService,
                       ObjectMapper objectMapper,
                       DataScopeService dataScopeService) {
        this.roleMapper = roleMapper;
        this.rolePermMapper = rolePermMapper;
        this.memberRoleMapper = memberRoleMapper;
        this.dataScopeMapper = dataScopeMapper;
        this.fieldPermMapper = fieldPermMapper;
        this.memberMapper = memberMapper;
        this.userMapper = userMapper;
        this.tenantMapper = tenantMapper;
        this.passwordEncoder = passwordEncoder;
        this.revocationService = revocationService;
        this.auditLogService = auditLogService;
        this.objectMapper = objectMapper;
        this.dataScopeService = dataScopeService;
    }

    public record EffectiveMemberAuth(
            Set<String> roleCodes,
            Set<String> permCodes,
            boolean canViewPurchasePrice,
            boolean canViewInventoryCost,
            boolean canViewGrossProfit,
            boolean canViewContactMobile
    ) {}

    public void seedPresetRoles(Long tenantId, Long bookId, Long ownerMemberId) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        Long bossRoleId = null;
        for (PermissionCatalog.PresetRoleDef def : PermissionCatalog.PRESET_ROLES) {
            SysRole existing = roleMapper.selectOne(new LambdaQueryWrapper<SysRole>()
                    .eq(SysRole::getTenantId, tenantId)
                    .eq(SysRole::getBookId, bookId)
                    .eq(SysRole::getRoleCode, def.roleCode()));
            SysRole role;
            if (existing == null) {
                role = new SysRole();
                role.setTenantId(tenantId);
                role.setBookId(bookId);
                role.setRoleCode(def.roleCode());
                role.setRoleName(def.roleName());
                role.setIsPreset(true);
                role.setIsImmutable(def.immutable());
                role.setStatus("ACTIVE");
                role.setVersion(0);
                role.setCreatedAt(now);
                role.setUpdatedAt(now);
                roleMapper.insert(role);

                for (String perm : def.perms()) {
                    SysRolePermission rp = new SysRolePermission();
                    rp.setTenantId(tenantId);
                    rp.setBookId(bookId);
                    rp.setRoleId(role.getId());
                    rp.setPermCode(perm);
                    rp.setCreatedAt(now);
                    rolePermMapper.insert(rp);
                }

                for (Map.Entry<String, Boolean> fp : def.fieldPerms().entrySet()) {
                    SysMemberFieldPerm mfp = new SysMemberFieldPerm();
                    mfp.setTenantId(tenantId);
                    mfp.setBookId(bookId);
                    mfp.setSubjectType("ROLE");
                    mfp.setSubjectId(role.getId());
                    mfp.setFieldGroup(fp.getKey());
                    mfp.setCanView(fp.getValue());
                    mfp.setUpdatedAt(now);
                    fieldPermMapper.insert(mfp);
                }
            } else {
                role = existing;
                if (Boolean.TRUE.equals(role.getIsPreset())) {
                    Set<String> owned = rolePermMapper.selectList(new LambdaQueryWrapper<SysRolePermission>()
                                    .eq(SysRolePermission::getBookId, bookId)
                                    .eq(SysRolePermission::getRoleId, role.getId()))
                            .stream().map(SysRolePermission::getPermCode).collect(Collectors.toSet());
                    for (String perm : def.perms()) {
                        if (owned.contains(perm)) {
                            continue;
                        }
                        SysRolePermission rp = new SysRolePermission();
                        rp.setTenantId(tenantId);
                        rp.setBookId(bookId);
                        rp.setRoleId(role.getId());
                        rp.setPermCode(perm);
                        rp.setCreatedAt(now);
                        rolePermMapper.insert(rp);
                    }
                }
            }
            if ("BOSS".equals(def.roleCode())) {
                bossRoleId = role.getId();
            }
        }

        if (bossRoleId != null && ownerMemberId != null) {
            Long cnt = memberRoleMapper.selectCount(new LambdaQueryWrapper<SysMemberRole>()
                    .eq(SysMemberRole::getTenantId, tenantId)
                    .eq(SysMemberRole::getBookId, bookId)
                    .eq(SysMemberRole::getMemberId, ownerMemberId)
                    .eq(SysMemberRole::getRoleId, bossRoleId));
            if (cnt == null || cnt == 0) {
                SysMemberRole mr = new SysMemberRole();
                mr.setTenantId(tenantId);
                mr.setBookId(bookId);
                mr.setMemberId(ownerMemberId);
                mr.setRoleId(bossRoleId);
                mr.setCreatedAt(now);
                memberRoleMapper.insert(mr);
            }
        }
    }

    public EffectiveMemberAuth resolveMemberAuth(Long tenantId, Long bookId, SysTenantMember member) {
        List<SysMemberRole> bindings = memberRoleMapper.selectList(new LambdaQueryWrapper<SysMemberRole>()
                .eq(SysMemberRole::getTenantId, tenantId)
                .eq(SysMemberRole::getBookId, bookId)
                .eq(SysMemberRole::getMemberId, member.getId()));
        Set<Long> roleIds = bindings.stream().map(SysMemberRole::getRoleId).collect(Collectors.toSet());

        if (roleIds.isEmpty()) {
            // 兼容 S0 历史种子（尚未执行角色初始化时）
            boolean isOwner = Boolean.TRUE.equals(member.getIsOwner());
            if (isOwner) {
                return new EffectiveMemberAuth(Set.of("BOSS"), PermissionCatalog.ALL_PERMS, true, true, true, true);
            }
            return new EffectiveMemberAuth(Set.of(), Set.of(), false, false, false, false);
        }

        List<SysRole> roles = roleMapper.selectList(new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getTenantId, tenantId)
                .eq(SysRole::getBookId, bookId)
                .in(SysRole::getId, roleIds)
                .eq(SysRole::getStatus, "ACTIVE"));
        Set<String> roleCodes = roles.stream().map(SysRole::getRoleCode).collect(Collectors.toCollection(LinkedHashSet::new));
        if (roleCodes.contains("BOSS")) {
            return new EffectiveMemberAuth(roleCodes, PermissionCatalog.ALL_PERMS, true, true, true, true);
        }

        List<SysRolePermission> rolePerms = rolePermMapper.selectList(new LambdaQueryWrapper<SysRolePermission>()
                .eq(SysRolePermission::getTenantId, tenantId)
                .eq(SysRolePermission::getBookId, bookId)
                .in(SysRolePermission::getRoleId, roleIds));
        Set<String> permCodes = rolePerms.stream().map(SysRolePermission::getPermCode).collect(Collectors.toCollection(LinkedHashSet::new));

        Map<String, Boolean> fieldMap = new LinkedHashMap<>();
        fieldMap.put("PURCHASE_PRICE", false);
        fieldMap.put("INVENTORY_COST", false);
        fieldMap.put("GROSS_PROFIT", false);
        fieldMap.put("CONTACT_MOBILE", false);

        List<SysMemberFieldPerm> roleFields = fieldPermMapper.selectList(new LambdaQueryWrapper<SysMemberFieldPerm>()
                .eq(SysMemberFieldPerm::getTenantId, tenantId)
                .eq(SysMemberFieldPerm::getBookId, bookId)
                .eq(SysMemberFieldPerm::getSubjectType, "ROLE")
                .in(SysMemberFieldPerm::getSubjectId, roleIds));
        for (SysMemberFieldPerm fp : roleFields) {
            if (Boolean.TRUE.equals(fp.getCanView())) {
                fieldMap.put(fp.getFieldGroup(), true);
            }
        }
        // 成员级显式覆盖
        List<SysMemberFieldPerm> memberFields = fieldPermMapper.selectList(new LambdaQueryWrapper<SysMemberFieldPerm>()
                .eq(SysMemberFieldPerm::getTenantId, tenantId)
                .eq(SysMemberFieldPerm::getBookId, bookId)
                .eq(SysMemberFieldPerm::getSubjectType, "MEMBER")
                .eq(SysMemberFieldPerm::getSubjectId, member.getId()));
        for (SysMemberFieldPerm fp : memberFields) {
            fieldMap.put(fp.getFieldGroup(), Boolean.TRUE.equals(fp.getCanView()));
        }

        return new EffectiveMemberAuth(
                roleCodes,
                permCodes,
                Boolean.TRUE.equals(fieldMap.get("PURCHASE_PRICE")),
                Boolean.TRUE.equals(fieldMap.get("INVENTORY_COST")),
                Boolean.TRUE.equals(fieldMap.get("GROSS_PROFIT")),
                Boolean.TRUE.equals(fieldMap.get("CONTACT_MOBILE"))
        );
    }

    public List<Map<String, Object>> listRoles() {
        TenantContext ctx = TenantContextHolder.require();
        List<SysRole> roles = roleMapper.selectList(new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getBookId, ctx.bookId())
                .orderByDesc(SysRole::getIsImmutable)
                .orderByDesc(SysRole::getIsPreset)
                .orderByAsc(SysRole::getId));
        List<SysRolePermission> allPerms = rolePermMapper.selectList(new LambdaQueryWrapper<SysRolePermission>()
                .eq(SysRolePermission::getBookId, ctx.bookId()));
        Map<Long, List<String>> permByRole = allPerms.stream()
                .collect(Collectors.groupingBy(SysRolePermission::getRoleId,
                        Collectors.mapping(SysRolePermission::getPermCode, Collectors.toList())));

        List<SysMemberDataScope> roleScopeRows = dataScopeMapper.selectList(new LambdaQueryWrapper<SysMemberDataScope>()
                .eq(SysMemberDataScope::getBookId, ctx.bookId())
                .eq(SysMemberDataScope::getSubjectType, "ROLE"));
        Map<Long, List<SysMemberDataScope>> scopeByRole = roleScopeRows.stream()
                .collect(Collectors.groupingBy(SysMemberDataScope::getSubjectId));

        List<SysMemberFieldPerm> roleFields = fieldPermMapper.selectList(new LambdaQueryWrapper<SysMemberFieldPerm>()
                .eq(SysMemberFieldPerm::getBookId, ctx.bookId())
                .eq(SysMemberFieldPerm::getSubjectType, "ROLE"));
        Map<Long, Map<String, Boolean>> fieldByRole = new LinkedHashMap<>();
        for (SysMemberFieldPerm fp : roleFields) {
            fieldByRole.computeIfAbsent(fp.getSubjectId(), k -> new LinkedHashMap<>())
                    .put(fp.getFieldGroup(), Boolean.TRUE.equals(fp.getCanView()));
        }

        List<Map<String, Object>> result = new ArrayList<>();
        for (SysRole role : roles) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", role.getId());
            item.put("roleCode", role.getRoleCode());
            item.put("roleName", role.getRoleName());
            item.put("isPreset", Boolean.TRUE.equals(role.getIsPreset()));
            item.put("isImmutable", Boolean.TRUE.equals(role.getIsImmutable()));
            item.put("status", role.getStatus());
            item.put("version", role.getVersion());
            item.put("permCodes", permByRole.getOrDefault(role.getId(), List.of()));
            item.put("fieldPerms", fieldByRole.getOrDefault(role.getId(), Map.of()));
            item.put("dataScopes", dataScopeService.toClientMaps(scopeByRole.getOrDefault(role.getId(), List.of())));
            result.add(item);
        }
        return result;
    }

    @Transactional
    public Map<String, Object> createRole(String roleCode, String roleName, List<String> permCodes, Map<String, Boolean> fieldPerms) {
        TenantContext ctx = TenantContextHolder.require();
        String code = roleCode.trim().toUpperCase();
        Long dup = roleMapper.selectCount(new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getBookId, ctx.bookId())
                .eq(SysRole::getRoleCode, code));
        if (dup != null && dup > 0) {
            throw new BizException(ErrorCode.ERR_UNIQUE_CONFLICT, "角色编码已存在：" + code);
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        SysRole role = new SysRole();
        role.setTenantId(ctx.tenantId());
        role.setBookId(ctx.bookId());
        role.setRoleCode(code);
        role.setRoleName(roleName.trim());
        role.setIsPreset(false);
        role.setIsImmutable(false);
        role.setStatus("ACTIVE");
        role.setVersion(0);
        role.setCreatedBy(ctx.memberId());
        role.setCreatedAt(now);
        role.setUpdatedBy(ctx.memberId());
        role.setUpdatedAt(now);
        roleMapper.insert(role);

        replaceRolePermissions(ctx, role.getId(), permCodes, fieldPerms, now);
        auditLogService.append("SYSTEM", "ROLE_CREATE", "ROLE", role.getId(), role.getRoleCode(), null, Map.of("roleName", role.getRoleName(), "permCodes", permCodes == null ? List.of() : permCodes));
        return Map.of("id", role.getId(), "roleCode", role.getRoleCode(), "roleName", role.getRoleName());
    }

    @Transactional
    public Map<String, Object> updateRole(Long roleId, String roleName, List<String> permCodes,
                                          Map<String, Boolean> fieldPerms, List<Map<String, Object>> dataScopes) {
        TenantContext ctx = TenantContextHolder.require();
        SysRole role = roleMapper.selectOne(new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getBookId, ctx.bookId())
                .eq(SysRole::getId, roleId));
        if (role == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "角色不存在");
        }
        if (Boolean.TRUE.equals(role.getIsImmutable())) {
            throw new BizException(ErrorCode.ERR_IMMUTABLE_ROLE, "预置老板角色拥有最高权限，禁止修改");
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        String oldName = role.getRoleName();
        if (roleName != null && !roleName.isBlank()) {
            role.setRoleName(roleName.trim());
        }
        role.setUpdatedBy(ctx.memberId());
        role.setUpdatedAt(now);
        roleMapper.updateById(role);

        replaceRolePermissions(ctx, role.getId(), permCodes, fieldPerms, now);
        if (dataScopes != null) {
            replaceSubjectScopes(ctx, "ROLE", role.getId(), dataScopes, now);
        }

        // 立即吊销所有绑定该角色的在线会话
        List<SysMemberRole> bound = memberRoleMapper.selectList(new LambdaQueryWrapper<SysMemberRole>()
                .eq(SysMemberRole::getBookId, ctx.bookId())
                .eq(SysMemberRole::getRoleId, roleId));
        for (SysMemberRole mr : bound) {
            revocationService.revokeMember(mr.getMemberId());
        }

        auditLogService.append("SYSTEM", "ROLE_UPDATE", "ROLE", role.getId(), role.getRoleCode(),
                Map.of("roleName", oldName),
                Map.of("roleName", role.getRoleName(), "permCodes", permCodes == null ? List.of() : permCodes));
        return Map.of("id", role.getId(), "roleCode", role.getRoleCode(), "roleName", role.getRoleName(), "revokedMembers", bound.size());
    }

    private void replaceSubjectScopes(TenantContext ctx, String subjectType, Long subjectId,
                                      List<Map<String, Object>> dataScopes, LocalDateTime now) {
        List<Map<String, Object>> normalized = dataScopeService.normalize(dataScopes);
        dataScopeMapper.delete(new LambdaQueryWrapper<SysMemberDataScope>()
                .eq(SysMemberDataScope::getBookId, ctx.bookId())
                .eq(SysMemberDataScope::getSubjectType, subjectType)
                .eq(SysMemberDataScope::getSubjectId, subjectId));
        for (Map<String, Object> sc : normalized) {
            SysMemberDataScope ds = new SysMemberDataScope();
            ds.setTenantId(ctx.tenantId());
            ds.setBookId(ctx.bookId());
            ds.setSubjectType(subjectType);
            ds.setSubjectId(subjectId);
            ds.setResourceType(String.valueOf(sc.get("resourceType")));
            ds.setScopeMode(String.valueOf(sc.get("scopeMode")));
            ds.setTargetIdsJson(objectMapper.writeValueAsString(sc.get("targetIds")));
            ds.setVersion(0);
            ds.setUpdatedBy(ctx.memberId());
            ds.setUpdatedAt(now);
            dataScopeMapper.insert(ds);
        }
    }

    private void replaceRolePermissions(TenantContext ctx, Long roleId, List<String> permCodes, Map<String, Boolean> fieldPerms, LocalDateTime now) {
        if (permCodes != null) {
            rolePermMapper.delete(new LambdaQueryWrapper<SysRolePermission>()
                    .eq(SysRolePermission::getBookId, ctx.bookId())
                    .eq(SysRolePermission::getRoleId, roleId));
            for (String code : new LinkedHashSet<>(permCodes)) {
                if (PermissionCatalog.ALL_PERMS.contains(code)) {
                    SysRolePermission rp = new SysRolePermission();
                    rp.setTenantId(ctx.tenantId());
                    rp.setBookId(ctx.bookId());
                    rp.setRoleId(roleId);
                    rp.setPermCode(code);
                    rp.setCreatedAt(now);
                    rolePermMapper.insert(rp);
                }
            }
        }
        if (fieldPerms != null) {
            fieldPermMapper.delete(new LambdaQueryWrapper<SysMemberFieldPerm>()
                    .eq(SysMemberFieldPerm::getBookId, ctx.bookId())
                    .eq(SysMemberFieldPerm::getSubjectType, "ROLE")
                    .eq(SysMemberFieldPerm::getSubjectId, roleId));
            for (Map.Entry<String, Boolean> entry : fieldPerms.entrySet()) {
                SysMemberFieldPerm fp = new SysMemberFieldPerm();
                fp.setTenantId(ctx.tenantId());
                fp.setBookId(ctx.bookId());
                fp.setSubjectType("ROLE");
                fp.setSubjectId(roleId);
                fp.setFieldGroup(entry.getKey());
                fp.setCanView(Boolean.TRUE.equals(entry.getValue()));
                fp.setUpdatedBy(ctx.memberId());
                fp.setUpdatedAt(now);
                fieldPermMapper.insert(fp);
            }
        }
    }

    public Map<String, Object> listMembersAndSeats() {
        TenantContext ctx = TenantContextHolder.require();
        PltTenant tenant = TenantContextHolder.runIgnoringTenant(() -> tenantMapper.selectById(ctx.tenantId()));
        List<SysTenantMember> members = memberMapper.selectList(new LambdaQueryWrapper<SysTenantMember>()
                .orderByDesc(SysTenantMember::getIsOwner)
                .orderByAsc(SysTenantMember::getId));
        Set<Long> userIds = members.stream().map(SysTenantMember::getUserId).collect(Collectors.toSet());
        Map<Long, PltUser> userMap = userIds.isEmpty() ? Map.of() :
                TenantContextHolder.runIgnoringTenant(() -> userMapper.selectByIds(userIds))
                        .stream().collect(Collectors.toMap(PltUser::getId, u -> u));

        List<SysMemberDataScope> memberScopeRows = dataScopeMapper.selectList(new LambdaQueryWrapper<SysMemberDataScope>()
                .eq(SysMemberDataScope::getBookId, ctx.bookId())
                .eq(SysMemberDataScope::getSubjectType, "MEMBER"));
        Map<Long, List<SysMemberDataScope>> scopeByMember = memberScopeRows.stream()
                .collect(Collectors.groupingBy(SysMemberDataScope::getSubjectId));

        List<SysMemberRole> allMemberRoles = memberRoleMapper.selectList(new LambdaQueryWrapper<SysMemberRole>()
                .eq(SysMemberRole::getBookId, ctx.bookId()));
        Map<Long, List<Long>> roleIdsByMember = allMemberRoles.stream()
                .collect(Collectors.groupingBy(SysMemberRole::getMemberId,
                        Collectors.mapping(SysMemberRole::getRoleId, Collectors.toList())));
        Map<Long, SysRole> roleMap = roleMapper.selectList(new LambdaQueryWrapper<SysRole>()
                        .eq(SysRole::getBookId, ctx.bookId()))
                .stream().collect(Collectors.toMap(SysRole::getId, r -> r));

        List<Map<String, Object>> items = new ArrayList<>();
        long activeSeats = 0;
        for (SysTenantMember m : members) {
            if ("ACTIVE".equals(m.getStatus())) {
                activeSeats++;
            }
            PltUser u = userMap.get(m.getUserId());
            List<Long> rIds = roleIdsByMember.getOrDefault(m.getId(), List.of());
            List<String> rNames = rIds.stream().map(roleMap::get).filter(r -> r != null).map(SysRole::getRoleName).toList();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("memberId", m.getId());
            row.put("userId", m.getUserId());
            row.put("username", u != null ? u.getUsername() : "");
            row.put("displayName", u != null ? u.getDisplayName() : "");
            row.put("mobile", u != null ? u.getMobile() : "");
            row.put("employeeId", m.getEmployeeId());
            row.put("seatType", m.getSeatType());
            row.put("isOwner", Boolean.TRUE.equals(m.getIsOwner()));
            row.put("status", m.getStatus());
            row.put("roleIds", rIds);
            row.put("roleNames", rNames);
            row.put("dataScopes", dataScopeService.toClientMaps(scopeByMember.getOrDefault(m.getId(), List.of())));
            items.add(row);
        }

        int maxSeats = tenant != null && tenant.getMaxSeats() != null ? tenant.getMaxSeats() : 10;
        return Map.of(
                "maxSeats", maxSeats,
                "usedSeats", activeSeats,
                "remainingSeats", Math.max(0, maxSeats - activeSeats),
                "planCode", "STANDARD",
                "items", items
        );
    }

    @Transactional
    public Map<String, Object> createTenantMember(String username, String displayName, String mobile, String rawPassword,
                                                  Long employeeId, List<Long> roleIds) {
        TenantContext ctx = TenantContextHolder.require();
        if (rawPassword == null || rawPassword.length() < 8) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "密码长度至少 8 位");
        }
        PltTenant tenant = TenantContextHolder.runIgnoringTenant(() -> tenantMapper.selectById(ctx.tenantId()));
        Long activeCount = memberMapper.selectCount(new LambdaQueryWrapper<SysTenantMember>()
                .eq(SysTenantMember::getStatus, "ACTIVE"));
        if (tenant != null && tenant.getMaxSeats() != null && activeCount != null && activeCount >= tenant.getMaxSeats()) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "企业授权席位已满（上限 " + tenant.getMaxSeats() + " 席），请联系平台扩容");
        }

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        PltUser user = TenantContextHolder.runIgnoringTenant(() -> {
            PltUser existing = userMapper.selectOne(new LambdaQueryWrapper<PltUser>()
                    .eq(PltUser::getUsername, username.trim()));
            if (existing != null) {
                return existing;
            }
            PltUser created = new PltUser();
            created.setUsername(username.trim());
            created.setDisplayName(displayName.trim());
            created.setMobile(mobile);
            created.setPasswordHash(passwordEncoder.encode(rawPassword));
            created.setFailedLoginCount(0);
            created.setStatus("ACTIVE");
            created.setCreatedAt(now);
            created.setUpdatedAt(now);
            userMapper.insert(created);
            return created;
        });

        Long dupMember = memberMapper.selectCount(new LambdaQueryWrapper<SysTenantMember>()
                .eq(SysTenantMember::getUserId, user.getId()));
        if (dupMember != null && dupMember > 0) {
            throw new BizException(ErrorCode.ERR_UNIQUE_CONFLICT, "该账号已是本企业成员");
        }

        SysTenantMember member = new SysTenantMember();
        member.setTenantId(ctx.tenantId());
        member.setUserId(user.getId());
        member.setEmployeeId(employeeId);
        member.setSeatType("STANDARD");
        member.setIsOwner(false);
        member.setStatus("ACTIVE");
        member.setCreatedAt(now);
        member.setUpdatedAt(now);
        memberMapper.insert(member);

        if (roleIds != null && !roleIds.isEmpty()) {
            assignMemberAuthorization(member.getId(), roleIds, null, null);
        }

        auditLogService.append("SYSTEM", "MEMBER_CREATE", "MEMBER", member.getId(), user.getUsername(), null,
                Map.of("username", user.getUsername(), "displayName", user.getDisplayName(), "roleIds", roleIds == null ? List.of() : roleIds));
        return Map.of("memberId", member.getId(), "userId", user.getId(), "username", user.getUsername());
    }

    @Transactional
    public Map<String, Object> assignMemberAuthorization(Long memberId,
                                                         List<Long> roleIds,
                                                         List<Map<String, Object>> dataScopes,
                                                         Map<String, Boolean> fieldPerms) {
        TenantContext ctx = TenantContextHolder.require();
        SysTenantMember target = memberMapper.selectById(memberId);
        if (target == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "企业成员不存在");
        }

        SysRole bossRole = roleMapper.selectOne(new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getBookId, ctx.bookId())
                .eq(SysRole::getRoleCode, "BOSS"));

        Set<Long> newRoleIds = roleIds == null ? Set.of() : new LinkedHashSet<>(roleIds);
        if (bossRole != null && !newRoleIds.contains(bossRole.getId())) {
            // 校验是否正在移除本账套最后一个老板
            Long currentHasBoss = memberRoleMapper.selectCount(new LambdaQueryWrapper<SysMemberRole>()
                    .eq(SysMemberRole::getBookId, ctx.bookId())
                    .eq(SysMemberRole::getMemberId, memberId)
                    .eq(SysMemberRole::getRoleId, bossRole.getId()));
            if (currentHasBoss != null && currentHasBoss > 0) {
                Long otherBossCount = memberRoleMapper.selectCount(new LambdaQueryWrapper<SysMemberRole>()
                        .eq(SysMemberRole::getBookId, ctx.bookId())
                        .eq(SysMemberRole::getRoleId, bossRole.getId())
                        .ne(SysMemberRole::getMemberId, memberId));
                if (otherBossCount == null || otherBossCount == 0) {
                    throw new BizException(ErrorCode.ERR_LAST_OWNER_PROTECTED, "禁止撤销企业最后一个老板角色");
                }
            }
        }

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        memberRoleMapper.delete(new LambdaQueryWrapper<SysMemberRole>()
                .eq(SysMemberRole::getBookId, ctx.bookId())
                .eq(SysMemberRole::getMemberId, memberId));
        for (Long rid : newRoleIds) {
            SysRole r = roleMapper.selectOne(new LambdaQueryWrapper<SysRole>()
                    .eq(SysRole::getBookId, ctx.bookId())
                    .eq(SysRole::getId, rid));
            if (r == null) {
                throw new BizException(ErrorCode.ERR_NOT_FOUND, "角色不存在：" + rid);
            }
            SysMemberRole mr = new SysMemberRole();
            mr.setTenantId(ctx.tenantId());
            mr.setBookId(ctx.bookId());
            mr.setMemberId(memberId);
            mr.setRoleId(rid);
            mr.setCreatedAt(now);
            memberRoleMapper.insert(mr);
        }

        if (dataScopes != null) {
            replaceSubjectScopes(ctx, "MEMBER", memberId, dataScopes, now);
        }

        if (fieldPerms != null) {
            fieldPermMapper.delete(new LambdaQueryWrapper<SysMemberFieldPerm>()
                    .eq(SysMemberFieldPerm::getBookId, ctx.bookId())
                    .eq(SysMemberFieldPerm::getSubjectType, "MEMBER")
                    .eq(SysMemberFieldPerm::getSubjectId, memberId));
            for (Map.Entry<String, Boolean> entry : fieldPerms.entrySet()) {
                SysMemberFieldPerm fp = new SysMemberFieldPerm();
                fp.setTenantId(ctx.tenantId());
                fp.setBookId(ctx.bookId());
                fp.setSubjectType("MEMBER");
                fp.setSubjectId(memberId);
                fp.setFieldGroup(entry.getKey());
                fp.setCanView(Boolean.TRUE.equals(entry.getValue()));
                fp.setUpdatedBy(ctx.memberId());
                fp.setUpdatedAt(now);
                fieldPermMapper.insert(fp);
            }
        }

        // 立即吊销该成员会话，确保新权限瞬间生效
        revocationService.revokeMember(memberId);
        auditLogService.append("SYSTEM", "MEMBER_AUTH_UPDATE", "MEMBER", memberId, String.valueOf(memberId),
                null, Map.of("roleIds", newRoleIds, "fieldPerms", fieldPerms == null ? Map.of() : fieldPerms));

        return Map.of("memberId", memberId, "roleIds", newRoleIds, "sessionRevoked", true);
    }

    public Map<String, Object> queryPermissions(String dimension, Long targetId) {
        TenantContext ctx = TenantContextHolder.require();
        String dim = dimension == null ? "MEMBER" : dimension.toUpperCase();
        if ("ROLE".equals(dim)) {
            SysRole role = roleMapper.selectOne(new LambdaQueryWrapper<SysRole>()
                    .eq(SysRole::getBookId, ctx.bookId())
                    .eq(SysRole::getId, targetId));
            if (role == null) {
                throw new BizException(ErrorCode.ERR_NOT_FOUND, "角色不存在");
            }
            List<String> perms = rolePermMapper.selectList(new LambdaQueryWrapper<SysRolePermission>()
                            .eq(SysRolePermission::getBookId, ctx.bookId())
                            .eq(SysRolePermission::getRoleId, targetId))
                    .stream().map(SysRolePermission::getPermCode).toList();
            List<SysMemberDataScope> scopes = dataScopeMapper.selectList(new LambdaQueryWrapper<SysMemberDataScope>()
                    .eq(SysMemberDataScope::getBookId, ctx.bookId())
                    .eq(SysMemberDataScope::getSubjectType, "ROLE")
                    .eq(SysMemberDataScope::getSubjectId, targetId));
            List<SysMemberFieldPerm> fields = fieldPermMapper.selectList(new LambdaQueryWrapper<SysMemberFieldPerm>()
                    .eq(SysMemberFieldPerm::getBookId, ctx.bookId())
                    .eq(SysMemberFieldPerm::getSubjectType, "ROLE")
                    .eq(SysMemberFieldPerm::getSubjectId, targetId));
            return Map.of(
                    "dimension", "ROLE",
                    "targetId", role.getId(),
                    "targetName", role.getRoleName(),
                    "permCodes", perms,
                    "dataScopes", dataScopeService.toClientMaps(scopes),
                    "effectiveScopes", dataScopeService.explainRole(targetId),
                    "fieldPerms", fields
            );
        }

        SysTenantMember member = memberMapper.selectById(targetId);
        if (member == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "企业成员不存在");
        }
        EffectiveMemberAuth eff = resolveMemberAuth(ctx.tenantId(), ctx.bookId(), member);
        List<SysMemberDataScope> scopes = dataScopeMapper.selectList(new LambdaQueryWrapper<SysMemberDataScope>()
                .eq(SysMemberDataScope::getBookId, ctx.bookId())
                .eq(SysMemberDataScope::getSubjectType, "MEMBER")
                .eq(SysMemberDataScope::getSubjectId, targetId));
        return Map.of(
                "dimension", "MEMBER",
                "targetId", member.getId(),
                "roleCodes", eff.roleCodes(),
                "permCodes", eff.permCodes(),
                "dataScopes", dataScopeService.toClientMaps(scopes),
                "effectiveScopes", dataScopeService.explainMember(targetId),
                "fieldPerms", Map.of(
                        "PURCHASE_PRICE", eff.canViewPurchasePrice(),
                        "INVENTORY_COST", eff.canViewInventoryCost(),
                        "GROSS_PROFIT", eff.canViewGrossProfit(),
                        "CONTACT_MOBILE", eff.canViewContactMobile()
                )
        );
    }
}
