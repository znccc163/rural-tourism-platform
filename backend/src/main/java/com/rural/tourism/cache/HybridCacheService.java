package com.rural.tourism.cache;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 双模缓存服务：优先使用 Redis，当未启用 Redis 或连接不可用时通过熔断冷却平滑降级到本地内存缓存
 */
@Primary
@Service
public class HybridCacheService implements CacheService {

    private static final Logger log = LoggerFactory.getLogger(HybridCacheService.class);

    private static final DefaultRedisScript<Long> INCR_EXPIRE_SCRIPT = new DefaultRedisScript<>(
            "local c = redis.call('incr', KEYS[1]); " +
                    "if c == 1 and tonumber(ARGV[1]) > 0 then " +
                    "  redis.call('expire', KEYS[1], tonumber(ARGV[1])); " +
                    "end; " +
                    "return c;",
            Long.class
    );

    private final StringRedisTemplate redisTemplate;
    private final InMemoryCacheService memoryCache;
    private final boolean redisEnabled;
    private final long retryCooldownMs;

    private volatile long redisDownUntilMillis = 0L;

    public HybridCacheService(ObjectProvider<StringRedisTemplate> redisTemplateProvider,
                              InMemoryCacheService memoryCache,
                              @Value("${app.cache.redis-enabled:true}") boolean redisEnabled,
                              @Value("${app.cache.redis-retry-cooldown-seconds:60}") long retryCooldownSeconds) {
        this.redisTemplate = redisTemplateProvider.getIfAvailable();
        this.memoryCache = memoryCache;
        this.redisEnabled = redisEnabled;
        this.retryCooldownMs = Math.max(5L, retryCooldownSeconds) * 1000L;
    }

    @PostConstruct
    public void init() {
        if (!redisEnabled || redisTemplate == null) {
            log.info("缓存模式初始化：Redis 未启用，使用本地内存缓存 (InMemoryCacheService)");
            return;
        }
        try {
            String pong = redisTemplate.execute((RedisConnection conn) -> conn.ping());
            log.info("缓存模式初始化：Redis 连接成功 (PING={})，启用分布式缓存", pong);
        } catch (Exception ex) {
            tripCircuitBreaker("启动探测 Redis 失败，已自动平滑降级为本地内存缓存", ex);
        }
    }

    @Override
    public String get(String key) {
        if (shouldUseRedis()) {
            try {
                return redisTemplate.opsForValue().get(key);
            } catch (Exception ex) {
                tripCircuitBreaker("Redis get 异常，降级内存缓存", ex);
            }
        }
        return memoryCache.get(key);
    }

    @Override
    public void set(String key, String value, long ttlSeconds) {
        if (shouldUseRedis()) {
            try {
                if (ttlSeconds > 0) {
                    redisTemplate.opsForValue().set(key, value, ttlSeconds, TimeUnit.SECONDS);
                } else {
                    redisTemplate.opsForValue().set(key, value);
                }
                return;
            } catch (Exception ex) {
                tripCircuitBreaker("Redis set 异常，降级内存缓存", ex);
            }
        }
        memoryCache.set(key, value, ttlSeconds);
    }

    @Override
    public void delete(String key) {
        if (shouldUseRedis()) {
            try {
                redisTemplate.delete(key);
            } catch (Exception ex) {
                tripCircuitBreaker("Redis delete 异常，降级内存缓存", ex);
            }
        }
        memoryCache.delete(key);
    }

    @Override
    public void deleteByPrefix(String prefix) {
        if (prefix == null || prefix.isEmpty()) {
            return;
        }
        if (shouldUseRedis()) {
            try {
                Set<String> matchedKeys = redisTemplate.execute((RedisConnection conn) -> {
                    Set<String> keys = new HashSet<>();
                    ScanOptions options = ScanOptions.scanOptions().match(prefix + "*").count(200).build();
                    try (Cursor<byte[]> cursor = conn.scan(options)) {
                        while (cursor.hasNext()) {
                            keys.add(new String(cursor.next(), StandardCharsets.UTF_8));
                        }
                    } catch (Exception ignored) {
                        // cursor close
                    }
                    return keys;
                });
                if (matchedKeys != null && !matchedKeys.isEmpty()) {
                    redisTemplate.delete(matchedKeys);
                }
            } catch (Exception ex) {
                tripCircuitBreaker("Redis deleteByPrefix 异常，降级内存缓存", ex);
            }
        }
        memoryCache.deleteByPrefix(prefix);
    }

    @Override
    public boolean setIfAbsent(String key, String value, long ttlSeconds) {
        if (shouldUseRedis()) {
            try {
                Boolean ok = ttlSeconds > 0
                        ? redisTemplate.opsForValue().setIfAbsent(key, value, ttlSeconds, TimeUnit.SECONDS)
                        : redisTemplate.opsForValue().setIfAbsent(key, value);
                return Boolean.TRUE.equals(ok);
            } catch (Exception ex) {
                tripCircuitBreaker("Redis setIfAbsent 异常，降级内存缓存", ex);
            }
        }
        return memoryCache.setIfAbsent(key, value, ttlSeconds);
    }

    @Override
    public long increment(String key, long ttlSeconds) {
        if (shouldUseRedis()) {
            try {
                Long val = redisTemplate.execute(
                        INCR_EXPIRE_SCRIPT,
                        Collections.singletonList(key),
                        String.valueOf(ttlSeconds)
                );
                return val != null ? val : 1L;
            } catch (Exception ex) {
                tripCircuitBreaker("Redis increment 异常，降级内存缓存", ex);
            }
        }
        return memoryCache.increment(key, ttlSeconds);
    }

    @Override
    public long getLong(String key) {
        String val = get(key);
        if (val == null) {
            return 0L;
        }
        try {
            return Long.parseLong(val);
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    @Override
    public long getTtlSeconds(String key) {
        if (shouldUseRedis()) {
            try {
                Long expire = redisTemplate.getExpire(key, TimeUnit.SECONDS);
                if (expire == null || expire == -2L) {
                    return 0L;
                }
                return expire;
            } catch (Exception ex) {
                tripCircuitBreaker("Redis getExpire 异常，降级内存缓存", ex);
            }
        }
        return memoryCache.getTtlSeconds(key);
    }

    @Override
    public boolean isRedisActive() {
        return shouldUseRedis();
    }

    private boolean shouldUseRedis() {
        return redisEnabled && redisTemplate != null && System.currentTimeMillis() >= redisDownUntilMillis;
    }

    private void tripCircuitBreaker(String reason, Exception ex) {
        long now = System.currentTimeMillis();
        boolean firstTrip = now >= redisDownUntilMillis;
        redisDownUntilMillis = now + retryCooldownMs;
        if (firstTrip) {
            log.warn("{} (将在 {}s 后尝试自动重连): {}", reason, retryCooldownMs / 1000L, ex.getMessage());
        }
    }
}
