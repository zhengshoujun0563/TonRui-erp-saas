package com.shengyitong.erp.platform.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Locale;

/**
 * 平台运营身份白名单，格式 tenantCode:username，逗号分隔。
 * 与租户老板角色解耦，只有名单内账号登录后才注入 platform:tenant:manage。
 */
@ConfigurationProperties(prefix = "shengyitong.platform")
public class PlatformOperatorProperties {

    private String operators = "PLATFORM:platform_admin";

    public String getOperators() {
        return operators;
    }

    public void setOperators(String operators) {
        this.operators = operators;
    }

    public boolean isOperator(String tenantCode, String username) {
        if (tenantCode == null || username == null || operators == null || operators.isBlank()) {
            return false;
        }
        String tenant = tenantCode.trim().toUpperCase(Locale.ROOT);
        String user = username.trim().toLowerCase(Locale.ROOT);
        for (String pair : operators.split(",")) {
            String item = pair.trim();
            int idx = item.indexOf(':');
            if (idx <= 0 || idx >= item.length() - 1) {
                continue;
            }
            String cfgTenant = item.substring(0, idx).trim().toUpperCase(Locale.ROOT);
            String cfgUser = item.substring(idx + 1).trim().toLowerCase(Locale.ROOT);
            if (tenant.equals(cfgTenant) && user.equals(cfgUser)) {
                return true;
            }
        }
        return false;
    }
}
