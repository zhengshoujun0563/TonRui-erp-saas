package com.shengyitong.erp.platform.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.shengyitong.erp.common.api.BizException;
import com.shengyitong.erp.common.api.ErrorCode;
import com.shengyitong.erp.common.audit.AuditLogService;
import com.shengyitong.erp.common.config.SessionRevocationService;
import com.shengyitong.erp.common.config.TenantSessionFilter;
import com.shengyitong.erp.common.context.TenantContext;
import com.shengyitong.erp.common.context.TenantContextHolder;
import com.shengyitong.erp.platform.entity.PltTenant;
import com.shengyitong.erp.platform.entity.PltUser;
import com.shengyitong.erp.platform.entity.SysBook;
import com.shengyitong.erp.platform.entity.SysLoginTimeRule;
import com.shengyitong.erp.platform.entity.SysTenantMember;
import com.shengyitong.erp.platform.mapper.PltTenantMapper;
import com.shengyitong.erp.platform.mapper.PltUserMapper;
import com.shengyitong.erp.platform.mapper.SysBookMapper;
import com.shengyitong.erp.platform.mapper.SysLoginTimeRuleMapper;
import com.shengyitong.erp.platform.mapper.SysTenantMemberMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AuthService {

    private final PltTenantMapper tenantMapper;
    private final PltUserMapper userMapper;
    private final SysTenantMemberMapper memberMapper;
    private final SysBookMapper bookMapper;
    private final SysLoginTimeRuleMapper loginRuleMapper;
    private final RbacService rbacService;
    private final SessionRevocationService revocationService;
    private final AuditLogService auditLogService;
    private final PasswordEncoder passwordEncoder;
    private final PlatformOperatorProperties platformOperators;

    public AuthService(PltTenantMapper tenantMapper,
                       PltUserMapper userMapper,
                       SysTenantMemberMapper memberMapper,
                       SysBookMapper bookMapper,
                       SysLoginTimeRuleMapper loginRuleMapper,
                       RbacService rbacService,
                       SessionRevocationService revocationService,
                       AuditLogService auditLogService,
                       PasswordEncoder passwordEncoder,
                       PlatformOperatorProperties platformOperators) {
        this.tenantMapper = tenantMapper;
        this.userMapper = userMapper;
        this.memberMapper = memberMapper;
        this.bookMapper = bookMapper;
        this.loginRuleMapper = loginRuleMapper;
        this.rbacService = rbacService;
        this.revocationService = revocationService;
        this.auditLogService = auditLogService;
        this.passwordEncoder = passwordEncoder;
        this.platformOperators = platformOperators;
    }

    public Map<String, Object> login(String tenantCode, String username, String rawPassword, HttpServletRequest request) {
        return TenantContextHolder.runIgnoringTenant(() -> {
            PltTenant tenant = tenantMapper.selectOne(new LambdaQueryWrapper<PltTenant>()
                    .eq(PltTenant::getTenantCode, tenantCode));
            if (tenant == null || !"ACTIVE".equals(tenant.getStatus())) {
                throw new BizException(ErrorCode.AUTH_UNAUTHENTICATED, "企业编码不存在或已停用");
            }
            if (tenant.getExpireAt() != null && tenant.getExpireAt().isBefore(LocalDateTime.now(ZoneOffset.UTC))) {
                throw new BizException(ErrorCode.AUTH_FORBIDDEN, "企业租户服务已到期");
            }

            PltUser user = userMapper.selectOne(new LambdaQueryWrapper<PltUser>()
                    .eq(PltUser::getUsername, username));
            if (user == null || !"ACTIVE".equals(user.getStatus())) {
                throw new BizException(ErrorCode.AUTH_UNAUTHENTICATED, "账号或密码错误");
            }
            if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(LocalDateTime.now(ZoneOffset.UTC))) {
                throw new BizException(ErrorCode.AUTH_ACCOUNT_LOCKED);
            }
            if (!passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
                int fails = (user.getFailedLoginCount() == null ? 0 : user.getFailedLoginCount()) + 1;
                user.setFailedLoginCount(fails);
                if (fails >= 5) {
                    user.setLockedUntil(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(15));
                }
                userMapper.updateById(user);
                throw new BizException(ErrorCode.AUTH_UNAUTHENTICATED, "账号或密码错误");
            }
            if (user.getFailedLoginCount() != null && user.getFailedLoginCount() > 0) {
                user.setFailedLoginCount(0);
                user.setLockedUntil(null);
                userMapper.updateById(user);
            }

            SysTenantMember member = memberMapper.selectOne(new LambdaQueryWrapper<SysTenantMember>()
                    .eq(SysTenantMember::getTenantId, tenant.getId())
                    .eq(SysTenantMember::getUserId, user.getId())
                    .eq(SysTenantMember::getStatus, "ACTIVE"));
            if (member == null) {
                throw new BizException(ErrorCode.AUTH_FORBIDDEN, "该账号未归属指定企业");
            }

            // 校验安全登录时间窗（SYS-09，老板账号默认保留紧急通道，避免误锁死系统）
            SysLoginTimeRule loginRule = loginRuleMapper.selectOne(new LambdaQueryWrapper<SysLoginTimeRule>()
                    .eq(SysLoginTimeRule::getTenantId, tenant.getId()));
            if (loginRule != null && Boolean.TRUE.equals(loginRule.getEnabled()) && !Boolean.TRUE.equals(member.getIsOwner())) {
                enforceLoginTimeWindow(loginRule);
            }

            SysBook book = bookMapper.selectOne(new LambdaQueryWrapper<SysBook>()
                    .eq(SysBook::getTenantId, tenant.getId())
                    .orderByAsc(SysBook::getId)
                    .last("LIMIT 1"));
            if (book == null) {
                throw new BizException(ErrorCode.ERR_INTERNAL, "企业未初始化默认账套");
            }

            RbacService.EffectiveMemberAuth eff = rbacService.resolveMemberAuth(tenant.getId(), book.getId(), member);
            Set<String> permCodes = new LinkedHashSet<>(eff.permCodes());
            if (platformOperators.isOperator(tenant.getTenantCode(), user.getUsername())) {
                permCodes.add(PermissionCatalog.PLATFORM_TENANT_MANAGE);
            }

            TenantContext ctx = new TenantContext(
                    user.getId(),
                    member.getId(),
                    user.getDisplayName(),
                    tenant.getId(),
                    tenant.getTenantCode(),
                    tenant.getTenantName(),
                    book.getId(),
                    eff.roleCodes(),
                    permCodes,
                    eff.canViewPurchasePrice(),
                    eff.canViewInventoryCost(),
                    eff.canViewGrossProfit(),
                    eff.canViewContactMobile()
            );

            HttpSession oldSession = request.getSession(false);
            if (oldSession != null) {
                oldSession.invalidate();
            }
            HttpSession session = request.getSession(true);
            session.setAttribute(TenantContextHolder.SESSION_ATTR_KEY, ctx);
            session.setAttribute(TenantSessionFilter.SESSION_ISSUED_AT_KEY, System.currentTimeMillis());
            if (loginRule != null && loginRule.getSessionTimeoutMin() != null && loginRule.getSessionTimeoutMin() >= 15) {
                session.setMaxInactiveInterval(loginRule.getSessionTimeoutMin() * 60);
            }

            return buildCurrentUserPayload(ctx, book);
        });
    }

    private void enforceLoginTimeWindow(SysLoginTimeRule rule) {
        LocalDateTime cnNow = LocalDateTime.now(ZoneId.of("Asia/Shanghai"));
        int dayOfWeek = cnNow.getDayOfWeek().getValue();
        Set<Integer> allowedDays = Arrays.stream((rule.getWeekdaysMask() == null ? "" : rule.getWeekdaysMask()).split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(Integer::parseInt)
                .collect(Collectors.toSet());
        LocalTime nowTime = cnNow.toLocalTime();
        LocalTime start = LocalTime.parse(rule.getStartTime() == null ? "00:00" : rule.getStartTime());
        LocalTime end = LocalTime.parse(rule.getEndTime() == null ? "23:59" : rule.getEndTime());
        if (!allowedDays.contains(dayOfWeek) || nowTime.isBefore(start) || nowTime.isAfter(end)) {
            throw new BizException(ErrorCode.AUTH_LOGIN_TIME_DENIED,
                    "当前不在企业允许的登录时间窗口（" + rule.getStartTime() + "~" + rule.getEndTime() + "）内");
        }
    }

    public Map<String, Object> kickMemberSession(Long memberId) {
        TenantContext ctx = TenantContextHolder.require();
        SysTenantMember member = memberMapper.selectById(memberId);
        if (member == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "企业成员不存在");
        }
        revocationService.revokeMember(memberId);
        auditLogService.append("AUTH", "SESSION_KICK", "MEMBER", memberId, String.valueOf(memberId),
                null, Map.of("kickedBy", ctx.memberId()));
        return Map.of("memberId", memberId, "kicked", true);
    }

    public Map<String, Object> currentUser() {
        TenantContext ctx = TenantContextHolder.require();
        SysBook book = bookMapper.selectOne(new LambdaQueryWrapper<SysBook>()
                .eq(SysBook::getId, ctx.bookId()));
        return buildCurrentUserPayload(ctx, book);
    }

    public void assertDateNotLocked(LocalDate bizDate) {
        TenantContext ctx = TenantContextHolder.require();
        SysBook book = bookMapper.selectOne(new LambdaQueryWrapper<SysBook>()
                .eq(SysBook::getId, ctx.bookId()));
        if (book != null && book.getLockedUntilDate() != null && !bizDate.isAfter(book.getLockedUntilDate())) {
            throw new BizException(ErrorCode.ERR_PERIOD_LOCKED,
                    "单据日期 " + bizDate + " 处于锁账截止日 " + book.getLockedUntilDate() + " 之前，禁止操作");
        }
    }

    private Map<String, Object> buildCurrentUserPayload(TenantContext ctx, SysBook book) {
        return Map.ofEntries(
                Map.entry("userId", ctx.userId()),
                Map.entry("memberId", ctx.memberId()),
                Map.entry("displayName", ctx.displayName()),
                Map.entry("tenantId", ctx.tenantId()),
                Map.entry("tenantCode", ctx.tenantCode()),
                Map.entry("tenantName", ctx.tenantName()),
                Map.entry("bookId", ctx.bookId()),
                Map.entry("bookInitStatus", book != null ? book.getInitStatus() : "UNINITIALIZED"),
                Map.entry("initCutoffDate", book != null && book.getInitCutoffDate() != null ? book.getInitCutoffDate().toString() : ""),
                Map.entry("bookStartDate", book != null && book.getBookStartDate() != null ? book.getBookStartDate().toString() : ""),
                Map.entry("lockedUntilDate", book != null && book.getLockedUntilDate() != null ? book.getLockedUntilDate().toString() : ""),
                Map.entry("roleCodes", ctx.roleCodes()),
                Map.entry("permCodes", ctx.permCodes()),
                Map.entry("fieldPerms", Map.of(
                        "canViewPurchasePrice", ctx.canViewPurchasePrice(),
                        "canViewInventoryCost", ctx.canViewInventoryCost(),
                        "canViewGrossProfit", ctx.canViewGrossProfit(),
                        "canViewContactMobile", ctx.canViewContactMobile()
                ))
        );
    }
}
