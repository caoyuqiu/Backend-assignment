package com.yunshu.zhixue.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yunshu.zhixue.common.constant.ApiConstants;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 基于 Redis 的会话存取。会话值只保存最小身份信息，不含密码等敏感数据。
 */
@Component
@RequiredArgsConstructor
public class SessionManager {

    private static final String KEY_PREFIX = "ys:session:";
    private static final String ADMIN_USER_TOKENS_PREFIX = "ys:session:admin:user:";

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public void saveStudent(String token, SessionData data, Duration ttl) {
        save(SessionData.TYPE_STUDENT, token, data, ttl);
    }

    public void saveAdmin(String token, SessionData data, Duration ttl) {
        save(SessionData.TYPE_ADMIN, token, data, ttl);
        // 记录该后台账号的所有会话令牌，便于停用/重置密码时统一失效
        String userKey = ADMIN_USER_TOKENS_PREFIX + data.id();
        redis.opsForSet().add(userKey, token);
        redis.expire(userKey, ttl);
    }

    public SessionData get(String type, String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        String json = redis.opsForValue().get(key(type, token));
        if (json == null) {
            return null;
        }
        try {
            return objectMapper.readValue(json, SessionData.class);
        } catch (Exception e) {
            // 会话数据损坏按不存在处理
            return null;
        }
    }

    /** 续期（滑动过期）：不改变原始 TTL 语义，仅用于有滑动需求的场景。 */
    public void touch(String type, String token, Duration ttl) {
        redis.expire(key(type, token), ttl);
    }

    public void delete(String type, String token) {
        if (token != null && !token.isBlank()) {
            redis.delete(key(type, token));
        }
    }

    /** 查询会话剩余有效期；会话不存在时返回 0。 */
    public Duration ttl(String type, String token) {
        if (token == null || token.isBlank()) {
            return Duration.ZERO;
        }
        Long seconds = redis.getExpire(key(type, token), TimeUnit.SECONDS);
        if (seconds == null || seconds < 0) {
            return Duration.ZERO;
        }
        return Duration.ofSeconds(seconds);
    }

    /**
     * 使某个学员的全部学生会话失效；{@code exceptToken} 保留当前会话（修改密码时使用）。
     */
    public void deleteAllForStudent(Long studentId, String exceptToken) {
        if (studentId == null) {
            return;
        }
        Set<String> keys = redis.keys(KEY_PREFIX + SessionData.TYPE_STUDENT + ":*");
        if (keys == null || keys.isEmpty()) {
            return;
        }
        for (String key : keys) {
            String token = key.substring(key.lastIndexOf(':') + 1);
            if (token.equals(exceptToken)) {
                continue;
            }
            String json = redis.opsForValue().get(key);
            if (json == null) {
                continue;
            }
            try {
                SessionData data = objectMapper.readValue(json, SessionData.class);
                if (SessionData.TYPE_STUDENT.equals(data.type())
                        && studentId.equals(data.id())) {
                    redis.delete(key);
                }
            } catch (Exception ignored) {
                // 损坏会话不参与索引清理，等待自然过期
            }
        }
    }

    /** 使某个后台账号的所有会话失效（停用账号、重置密码时调用）。 */
    public void deleteAllForAdmin(Long adminId) {
        if (adminId == null) {
            return;
        }
        String userKey = ADMIN_USER_TOKENS_PREFIX + adminId;
        Set<String> tokens = redis.opsForSet().members(userKey);
        if (tokens != null) {
            for (String token : tokens) {
                redis.delete(key(SessionData.TYPE_ADMIN, token));
            }
        }
        redis.delete(userKey);
    }

    private void save(String type, String token, SessionData data, Duration ttl) {
        try {
            redis.opsForValue().set(key(type, token), objectMapper.writeValueAsString(data), ttl);
        } catch (Exception e) {
            throw new IllegalStateException("会话序列化失败", e);
        }
    }

    private String key(String type, String token) {
        return KEY_PREFIX + type + ":" + token;
    }
}
