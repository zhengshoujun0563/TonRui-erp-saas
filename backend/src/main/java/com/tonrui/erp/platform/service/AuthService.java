package com.tonrui.erp.platform.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tonrui.erp.common.api.BizException;
import com.tonrui.erp.common.api.ErrorCode;
import com.tonrui.erp.common.context.TenantContext;
import com.tonrui.erp.common.context.TenantContextHolder;
import com.tonrui.erp.platform.entity.PltTenant;
import com.tonrui.erp.platform.entity.PltUser;
import com.tonrui.erp.platform.entity.SysBook;
import com.tonrui.erp.platform.entity.SysTenantMember;
import com.tonrui.erp.platform.mapper.PltTenantMapper;
import com.tonrui.erp.platform.mapper.PltUserMapper;
import com.tonrui.erp.platform.mapper.SysBookMapper;
import com.tonrui.erp.platform.mapper.SysTenantMemberMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Set;

@Service
public class AuthService {

    private final PltTenantMapper tenantMapper;
    private final PltUserMapper userMapper;
    private final SysTenantMemberMapper memberMapper;
    private final SysBookMapper bookMapper;
    private final PasswordEncoder passwordEncoder;

    public AuthService(PltTenantMapper tenantMapper,
                       PltUserMapper userMapper,
                       SysTenantMemberMapper memberMapper,
                       SysBookMapper bookMapper,
                       PasswordEncoder passwordEncoder) {
        this.tenantMapper = tenantMapper;
        this.userMapper = userMapper;
        this.memberMapper = memberMapper;
        this.bookMapper = bookMapper;
        this.passwordEncoder = passwordEncoder;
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
            if (user == null || !"ENABLED".equals(user.getStatus())) {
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
                    .eq(SysTenantMember::getStatus, "ENABLED"));
            if (member == null) {
                throw new BizException(ErrorCode.AUTH_FORBIDDEN, "该账号未归属指定企业");
            }

            SysBook book = bookMapper.selectOne(new LambdaQueryWrapper<SysBook>()
                    .eq(SysBook::getTenantId, tenant.getId())
                    .orderByAsc(SysBook::getId)
                    .last("LIMIT 1"));
            if (book == null) {
                throw new BizException(ErrorCode.ERR_INTERNAL, "企业未初始化默认账套");
            }

            boolean isOwner = Boolean.TRUE.equals(member.getIsOwner());
            Set<String> roleCodes = isOwner ? Set.of("OWNER") : Set.of("STAFF");
            Set<String> permCodes = isOwner
                    ? Set.of("master:sku:view", "master:sku:write", "inv:other_in:view", "inv:other_in:write", "inv:other_in:post", "inv:other_in:unpost", "doc:recycle:manage")
                    : Set.of("master:sku:view", "inv:other_in:view", "inv:other_in:write");

            TenantContext ctx = new TenantContext(
                    user.getId(),
                    member.getId(),
                    member.getMemberName(),
                    tenant.getId(),
                    tenant.getTenantCode(),
                    tenant.getTenantName(),
                    book.getId(),
                    roleCodes,
                    permCodes,
                    isOwner,
                    isOwner,
                    isOwner,
                    isOwner
            );

            HttpSession oldSession = request.getSession(false);
            if (oldSession != null) {
                oldSession.invalidate();
            }
            HttpSession session = request.getSession(true);
            session.setAttribute(TenantContextHolder.SESSION_ATTR_KEY, ctx);

            return buildCurrentUserPayload(ctx, book);
        });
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
