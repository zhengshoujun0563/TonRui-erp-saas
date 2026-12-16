package com.shengyitong.erp.common.context;

import java.io.Serial;
import java.io.Serializable;
import java.util.Set;

/**
 * 服务端可信多租户上下文，严禁由前端参数直接传入，仅从 HttpSession 解析。
 */
public record TenantContext(
        Long userId,
        Long memberId,
        String displayName,
        Long tenantId,
        String tenantCode,
        String tenantName,
        Long bookId,
        Set<String> roleCodes,
        Set<String> permCodes,
        boolean canViewPurchasePrice,
        boolean canViewInventoryCost,
        boolean canViewGrossProfit,
        boolean canViewContactMobile
) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
}
