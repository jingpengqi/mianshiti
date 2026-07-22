package com.interview.util;

import cn.hutool.crypto.digest.DigestUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 简易幂等性工具（内存级别，单机可用）
 *
 * 原理：对请求参数做 SHA-256 签名，在指定窗口时间内禁止重复提交。
 * 适用于生成试题、收藏等接口的快速防重。
 * 如需分布式幂等，可替换为 Redis 实现。
 */
@Slf4j
@Component
public class IdempotentUtil {

    /** 签名 → 时间戳 */
    private final Map<String, Long> cache = new ConcurrentHashMap<>();

    /** 默认窗口：5 秒 */
    private static final long DEFAULT_WINDOW_MS = 5000L;

    /**
     * 检查是否重复请求
     *
     * @param key 请求唯一标识（如参数签名）
     * @return true 表示重复（请拦截），false 表示首次或已过期
     */
    public boolean isDuplicate(String key) {
        return isDuplicate(key, DEFAULT_WINDOW_MS);
    }

    /**
     * 检查是否重复请求，可指定时间窗口
     *
     * @param key      请求唯一标识
     * @param windowMs 时间窗口（毫秒）
     * @return true 表示重复
     */
    public boolean isDuplicate(String key, long windowMs) {
        long now = System.currentTimeMillis();
        Long lastTime = cache.get(key);

        if (lastTime != null && (now - lastTime) < windowMs) {
            log.warn("检测到重复请求, key={}, 距离上次: {}ms", key, now - lastTime);
            return true;
        }

        // 更新记录
        cache.put(key, now);
        return false;
    }

    /**
     * 对参数对象生成签名（按 JSON 序列化结果做 SHA-256）
     *
     * @param obj 请求参数
     * @return 签名字符串
     */
    public String sign(Object obj) {
        String json = cn.hutool.json.JSONUtil.toJsonStr(obj);
        return DigestUtil.sha256Hex(json);
    }

    /**
     * 基于用户 + 操作类型 + 参数生成唯一键
     */
    public String buildKey(Long userId, String action, Object params) {
        return userId + ":" + action + ":" + sign(params);
    }

    /**
     * 清理过期缓存（可定时调用）
     */
    public void cleanExpired(long windowMs) {
        long now = System.currentTimeMillis();
        cache.entrySet().removeIf(entry -> (now - entry.getValue()) > windowMs);
    }
}
