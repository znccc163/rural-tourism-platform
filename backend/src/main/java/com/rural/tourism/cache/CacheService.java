package com.rural.tourism.cache;

/**
 * 统一缓存抽象接口：支持 Redis 缓存与本地内存缓存平滑降级切换
 */
public interface CacheService {

    String get(String key);

    void set(String key, String value, long ttlSeconds);

    void delete(String key);

    void deleteByPrefix(String prefix);

    boolean setIfAbsent(String key, String value, long ttlSeconds);

    long increment(String key, long ttlSeconds);

    long getLong(String key);

    long getTtlSeconds(String key);

    boolean isRedisActive();
}
