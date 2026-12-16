package com.shengyitong.erp.common.config;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 会话吊销与强踢服务（BR-SYS-003 / BR-SYS-004）。
 * 优先写入 Redis 集群共享吊销时间戳，测试或无 Redis 降级为内存表，确保权限变更/强踢立即生效。
 */
@Service
public class SessionRevocationService {

    private static final String KEY_PREFIX = "set:session:revoked:";
    private final StringRedisTemplate redisTemplate;
    private final Map<Long, Long> localRevokedAt = new ConcurrentHashMap<>();

    public SessionRevocationService(ObjectProvider<StringRedisTemplate> redisTemplateProvider) {
        this.redisTemplate = redisTemplateProvider.getIfAvailable();
    }

    public void revokeMember(Long memberId) {
        if (memberId == null) {
            return;
        }
        long now = System.currentTimeMillis();
        localRevokedAt.put(memberId, now);
        if (redisTemplate != null) {
            try {
                redisTemplate.opsForValue().set(KEY_PREFIX + memberId, String.valueOf(now), Duration.ofHours(24));
            } catch (Exception ignored) {
                // 本地内存兜底已写入
            }
        }
    }

    public boolean isRevoked(Long memberId, Long sessionIssuedAt) {
        if (memberId == null || sessionIssuedAt == null) {
            return false;
        }
        Long local = localRevokedAt.get(memberId);
        if (local != null && local >= sessionIssuedAt) {
            return true;
        }
        if (redisTemplate != null) {
            try {
                String val = redisTemplate.opsForValue().get(KEY_PREFIX + memberId);
                if (val != null) {
                    long remote = Long.parseLong(val);
                    if (remote >= sessionIssuedAt) {
                        localRevokedAt.put(memberId, remote);
                        return true;
                    }
                }
            } catch (Exception ignored) {
                // 忽略测试环境无 Redis 连接
            }
        }
        return false;
    }
}
