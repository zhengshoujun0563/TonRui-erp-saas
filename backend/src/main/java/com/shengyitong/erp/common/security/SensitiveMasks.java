package com.shengyitong.erp.common.security;

/**
 * 服务端敏感字段展示脱敏。写库前不要调用。
 */
public final class SensitiveMasks {

    private SensitiveMasks() {
    }

    public static String mobile(String raw) {
        if (raw == null || raw.isBlank()) {
            return raw;
        }
        String m = raw.trim();
        if (m.length() < 7) {
            return "****";
        }
        return m.substring(0, 3) + "****" + m.substring(m.length() - 4);
    }

    public static String bankAccount(String raw) {
        if (raw == null || raw.isBlank()) {
            return raw;
        }
        String m = raw.trim();
        if (m.length() <= 4) {
            return "****";
        }
        return "****" + m.substring(m.length() - 4);
    }

    public static String idCard(String raw) {
        if (raw == null || raw.isBlank()) {
            return raw;
        }
        String m = raw.trim();
        if (m.length() < 8) {
            return "****";
        }
        return m.substring(0, 4) + "**********" + m.substring(m.length() - 4);
    }
}
