package com.shengyitong.erp.common.context;

import com.shengyitong.erp.common.api.BizException;
import com.shengyitong.erp.common.api.ErrorCode;

import java.util.function.Supplier;

public final class TenantContextHolder {

    public static final String SESSION_ATTR_KEY = "SET_TENANT_CONTEXT";

    private static final ThreadLocal<TenantContext> CONTEXT = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> IGNORE_TENANT = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private TenantContextHolder() {}

    public static void set(TenantContext ctx) {
        CONTEXT.set(ctx);
    }

    public static TenantContext getOrNull() {
        return CONTEXT.get();
    }

    public static TenantContext require() {
        TenantContext ctx = CONTEXT.get();
        if (ctx == null || ctx.tenantId() == null || ctx.bookId() == null) {
            throw new BizException(ErrorCode.AUTH_UNAUTHENTICATED);
        }
        return ctx;
    }

    public static boolean isIgnoreTenant() {
        return Boolean.TRUE.equals(IGNORE_TENANT.get());
    }

    public static <T> T runIgnoringTenant(Supplier<T> action) {
        Boolean prev = IGNORE_TENANT.get();
        IGNORE_TENANT.set(Boolean.TRUE);
        try {
            return action.get();
        } finally {
            IGNORE_TENANT.set(prev);
        }
    }

    public static void runIgnoringTenant(Runnable action) {
        runIgnoringTenant(() -> {
            action.run();
            return null;
        });
    }

    public static void clear() {
        CONTEXT.remove();
        IGNORE_TENANT.remove();
    }
}
