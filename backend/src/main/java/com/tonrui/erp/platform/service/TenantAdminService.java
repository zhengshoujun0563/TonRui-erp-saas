package com.tonrui.erp.platform.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tonrui.erp.common.api.BizException;
import com.tonrui.erp.common.api.ErrorCode;
import com.tonrui.erp.common.audit.AuditLogService;
import com.tonrui.erp.common.config.TenantBootstrapHook;
import com.tonrui.erp.common.context.TenantContext;
import com.tonrui.erp.common.context.TenantContextHolder;
import com.tonrui.erp.platform.entity.PltTenant;
import com.tonrui.erp.platform.entity.PltUser;
import com.tonrui.erp.platform.entity.SysBook;
import com.tonrui.erp.platform.entity.SysLoginTimeRule;
import com.tonrui.erp.platform.entity.SysTenantMember;
import com.tonrui.erp.platform.mapper.PltTenantMapper;
import com.tonrui.erp.platform.mapper.PltUserMapper;
import com.tonrui.erp.platform.mapper.SysBookMapper;
import com.tonrui.erp.platform.mapper.SysLoginTimeRuleMapper;
import com.tonrui.erp.platform.mapper.SysTenantMemberMapper;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * L1 平台租户运营服务 + L2 安全登录策略 + 账套状态受控读写服务。
 */
@Service
public class TenantAdminService {

    private final PltTenantMapper tenantMapper;
    private final PltUserMapper userMapper;
    private final SysTenantMemberMapper memberMapper;
    private final SysBookMapper bookMapper;
    private final SysLoginTimeRuleMapper loginRuleMapper;
    private final RbacService rbacService;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogService auditLogService;
    private final ObjectProvider<TenantBootstrapHook> bootstrapHooks;

    public TenantAdminService(PltTenantMapper tenantMapper,
                              PltUserMapper userMapper,
                              SysTenantMemberMapper memberMapper,
                              SysBookMapper bookMapper,
                              SysLoginTimeRuleMapper loginRuleMapper,
                              RbacService rbacService,
                              PasswordEncoder passwordEncoder,
                              AuditLogService auditLogService,
                              ObjectProvider<TenantBootstrapHook> bootstrapHooks) {
        this.tenantMapper = tenantMapper;
        this.userMapper = userMapper;
        this.memberMapper = memberMapper;
        this.bookMapper = bookMapper;
        this.loginRuleMapper = loginRuleMapper;
        this.rbacService = rbacService;
        this.passwordEncoder = passwordEncoder;
        this.auditLogService = auditLogService;
        this.bootstrapHooks = bootstrapHooks;
    }

    public List<Map<String, Object>> listTenants() {
        return TenantContextHolder.runIgnoringTenant(() -> {
            List<PltTenant> tenants = tenantMapper.selectList(new LambdaQueryWrapper<PltTenant>()
                    .orderByDesc(PltTenant::getCreatedAt));
            return tenants.stream().map(t -> {
                Long memberCount = memberMapper.selectCount(new LambdaQueryWrapper<SysTenantMember>()
                        .eq(SysTenantMember::getTenantId, t.getId())
                        .eq(SysTenantMember::getStatus, "ACTIVE"));
                SysBook book = bookMapper.selectOne(new LambdaQueryWrapper<SysBook>()
                        .eq(SysBook::getTenantId, t.getId())
                        .orderByAsc(SysBook::getId)
                        .last("LIMIT 1"));
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", t.getId());
                row.put("tenantCode", t.getTenantCode());
                row.put("tenantName", t.getTenantName());
                row.put("taxpayerType", t.getTaxpayerType());
                row.put("planCode", t.getPlanCode());
                row.put("maxSeats", t.getMaxSeats());
                row.put("usedSeats", memberCount == null ? 0 : memberCount);
                row.put("expireAt", t.getExpireAt());
                row.put("status", t.getStatus());
                row.put("bookId", book != null ? book.getId() : null);
                row.put("bookInitStatus", book != null ? book.getInitStatus() : "UNINITIALIZED");
                row.put("initCutoffDate", book != null ? book.getInitCutoffDate() : null);
                row.put("createdAt", t.getCreatedAt());
                return row;
            }).toList();
        });
    }

    @Transactional
    public Map<String, Object> provisionTenant(String tenantCode,
                                               String tenantName,
                                               String taxpayerType,
                                               String planCode,
                                               Integer maxSeats,
                                               LocalDateTime expireAt,
                                               String ownerUsername,
                                               String ownerDisplayName,
                                               String ownerPassword) {
        if (ownerPassword == null || ownerPassword.length() < 8) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "初始老板密码至少 8 位");
        }
        String normalizedCode = tenantCode.trim().toUpperCase();
        return TenantContextHolder.runIgnoringTenant(() -> {
            Long dup = tenantMapper.selectCount(new LambdaQueryWrapper<PltTenant>()
                    .eq(PltTenant::getTenantCode, normalizedCode));
            if (dup != null && dup > 0) {
                throw new BizException(ErrorCode.ERR_UNIQUE_CONFLICT, "企业编码已存在：" + normalizedCode);
            }

            LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
            PltTenant tenant = new PltTenant();
            tenant.setTenantCode(normalizedCode);
            tenant.setTenantName(tenantName.trim());
            tenant.setTaxpayerType(taxpayerType == null || taxpayerType.isBlank() ? "GENERAL" : taxpayerType);
            tenant.setPlanCode(planCode == null || planCode.isBlank() ? "STANDARD" : planCode);
            tenant.setMaxSeats(maxSeats == null || maxSeats < 1 ? 10 : maxSeats);
            tenant.setExpireAt(expireAt != null ? expireAt : now.plusYears(1));
            tenant.setStatus("ACTIVE");
            tenant.setVersion(0);
            tenant.setCreatedAt(now);
            tenant.setUpdatedAt(now);
            tenantMapper.insert(tenant);

            PltUser ownerUser = userMapper.selectOne(new LambdaQueryWrapper<PltUser>()
                    .eq(PltUser::getUsername, ownerUsername.trim()));
            if (ownerUser == null) {
                ownerUser = new PltUser();
                ownerUser.setUsername(ownerUsername.trim());
                ownerUser.setDisplayName(ownerDisplayName == null || ownerDisplayName.isBlank() ? "企业老板" : ownerDisplayName.trim());
                ownerUser.setPasswordHash(passwordEncoder.encode(ownerPassword));
                ownerUser.setFailedLoginCount(0);
                ownerUser.setStatus("ACTIVE");
                ownerUser.setVersion(0);
                ownerUser.setCreatedAt(now);
                ownerUser.setUpdatedAt(now);
                userMapper.insert(ownerUser);
            }

            SysTenantMember ownerMember = new SysTenantMember();
            ownerMember.setTenantId(tenant.getId());
            ownerMember.setUserId(ownerUser.getId());
            ownerMember.setSeatType("STANDARD");
            ownerMember.setIsOwner(true);
            ownerMember.setStatus("ACTIVE");
            ownerMember.setVersion(0);
            ownerMember.setCreatedAt(now);
            ownerMember.setUpdatedAt(now);
            memberMapper.insert(ownerMember);

            SysBook book = new SysBook();
            book.setTenantId(tenant.getId());
            book.setBookCode("MAIN");
            book.setBookName(tenant.getTenantName() + "主账套");
            book.setInitStatus("UNINITIALIZED");
            book.setStatus("ACTIVE");
            book.setVersion(0);
            book.setCreatedAt(now);
            book.setUpdatedAt(now);
            bookMapper.insert(book);

            ensureDefaultLoginRule(tenant.getId(), now);
            rbacService.seedPresetRoles(tenant.getId(), book.getId(), ownerMember.getId());

            bootstrapHooks.orderedStream().forEach(hook ->
                    hook.onTenantBookCreated(tenant.getId(), book.getId(), ownerMember.getId(), tenant.getTenantName()));

            Map<String, Object> resp = new LinkedHashMap<>();
            resp.put("tenantId", tenant.getId());
            resp.put("tenantCode", tenant.getTenantCode());
            resp.put("tenantName", tenant.getTenantName());
            resp.put("bookId", book.getId());
            resp.put("bookInitStatus", book.getInitStatus());
            resp.put("ownerMemberId", ownerMember.getId());
            resp.put("ownerUsername", ownerUser.getUsername());
            return resp;
        });
    }

    @Transactional
    public Map<String, Object> updateTenant(Long tenantId, String status, Integer maxSeats, String planCode) {
        return TenantContextHolder.runIgnoringTenant(() -> {
            PltTenant tenant = tenantMapper.selectById(tenantId);
            if (tenant == null) {
                throw new BizException(ErrorCode.ERR_NOT_FOUND, "租户不存在");
            }
            if (status != null && !status.isBlank()) {
                tenant.setStatus(status);
            }
            if (maxSeats != null && maxSeats >= 1) {
                tenant.setMaxSeats(maxSeats);
            }
            if (planCode != null && !planCode.isBlank()) {
                tenant.setPlanCode(planCode);
            }
            tenant.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
            tenantMapper.updateById(tenant);
            return Map.of("id", tenant.getId(), "status", tenant.getStatus(), "maxSeats", tenant.getMaxSeats(), "planCode", tenant.getPlanCode());
        });
    }

    public SysLoginTimeRule ensureDefaultLoginRule(Long tenantId, LocalDateTime now) {
        SysLoginTimeRule rule = loginRuleMapper.selectOne(new LambdaQueryWrapper<SysLoginTimeRule>()
                .eq(SysLoginTimeRule::getTenantId, tenantId));
        if (rule == null) {
            rule = new SysLoginTimeRule();
            rule.setTenantId(tenantId);
            rule.setEnabled(false);
            rule.setWeekdaysMask("1,2,3,4,5,6,7");
            rule.setStartTime("00:00");
            rule.setEndTime("23:59");
            rule.setApplyMode("ALL");
            rule.setSessionTimeoutMin(120);
            rule.setVersion(0);
            rule.setUpdatedAt(now);
            loginRuleMapper.insert(rule);
        }
        return rule;
    }

    public SysLoginTimeRule getSecurityLoginRule() {
        TenantContext ctx = TenantContextHolder.require();
        return ensureDefaultLoginRule(ctx.tenantId(), LocalDateTime.now(ZoneOffset.UTC));
    }

    @Transactional
    public SysLoginTimeRule updateSecurityLoginRule(Boolean enabled, String weekdaysMask, String startTime,
                                                    String endTime, String applyMode, Integer sessionTimeoutMin) {
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        SysLoginTimeRule rule = ensureDefaultLoginRule(ctx.tenantId(), now);
        if (enabled != null) rule.setEnabled(enabled);
        if (weekdaysMask != null && !weekdaysMask.isBlank()) rule.setWeekdaysMask(weekdaysMask);
        if (startTime != null && !startTime.isBlank()) rule.setStartTime(startTime);
        if (endTime != null && !endTime.isBlank()) rule.setEndTime(endTime);
        if (applyMode != null && !applyMode.isBlank()) rule.setApplyMode(applyMode);
        if (sessionTimeoutMin != null && sessionTimeoutMin >= 15 && sessionTimeoutMin <= 1440) {
            rule.setSessionTimeoutMin(sessionTimeoutMin);
        }
        rule.setUpdatedBy(ctx.memberId());
        rule.setUpdatedAt(now);
        loginRuleMapper.updateById(rule);
        auditLogService.append("SYSTEM", "SECURITY_LOGIN_UPDATE", "LOGIN_RULE", rule.getId(), ctx.tenantCode(), null,
                Map.of("enabled", rule.getEnabled(), "startTime", rule.getStartTime(), "endTime", rule.getEndTime(), "sessionTimeoutMin", rule.getSessionTimeoutMin()));
        return rule;
    }

    public SysBook getCurrentBook() {
        TenantContext ctx = TenantContextHolder.require();
        SysBook book = bookMapper.selectOne(new LambdaQueryWrapper<SysBook>()
                .eq(SysBook::getId, ctx.bookId()));
        if (book == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "当前账套不存在");
        }
        return book;
    }

    @Transactional
    public void markBookDraftInit() {
        SysBook book = getCurrentBook();
        if ("ENABLED".equals(book.getInitStatus())) {
            throw new BizException(ErrorCode.ERR_BOOK_ALREADY_ENABLED);
        }
        if ("UNINITIALIZED".equals(book.getInitStatus())) {
            book.setInitStatus("DRAFT_INIT");
            book.setUpdatedBy(TenantContextHolder.require().memberId());
            book.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
            bookMapper.updateById(book);
        }
    }

    @Transactional
    public SysBook markBookEnabled(LocalDate initCutoffDate) {
        TenantContext ctx = TenantContextHolder.require();
        SysBook book = getCurrentBook();
        if ("ENABLED".equals(book.getInitStatus())) {
            throw new BizException(ErrorCode.ERR_BOOK_ALREADY_ENABLED);
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        book.setInitStatus("ENABLED");
        book.setInitCutoffDate(initCutoffDate);
        book.setBookStartDate(initCutoffDate.plusDays(1));
        book.setLockedUntilDate(initCutoffDate);
        book.setEnabledAt(now);
        book.setEnabledBy(ctx.memberId());
        book.setUpdatedBy(ctx.memberId());
        book.setUpdatedAt(now);
        bookMapper.updateById(book);
        return book;
    }
}
