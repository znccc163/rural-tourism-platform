package com.rural.tourism.cache;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 线程安全的本地有界内存缓存（支持 TTL 过期与原子计数，用于单机部署或 Redis 不可用时的平滑降级）
 */
@Component
public class InMemoryCacheService implements CacheService {

    private static final int MAX_ENTRIES = 20000;
    private final ConcurrentHashMap<String, CacheEntry> store = new ConcurrentHashMap<>();

    @Override
    public String get(String key) {
        CacheEntry entry = store.get(key);
        if (entry == null) {
            return null;
        }
        long now = System.currentTimeMillis();
        if (entry.isExpired(now)) {
            store.remove(key, entry);
            return null;
        }
        return entry.counter != null ? String.valueOf(entry.counter.get()) : entry.value;
    }

    @Override
    public void set(String key, String value, long ttlSeconds) {
        evictIfNeeded();
        long expireAt = ttlToExpireAt(ttlSeconds);
        store.put(key, CacheEntry.ofValue(value, expireAt));
    }

    @Override
    public void delete(String key) {
        store.remove(key);
    }

    @Override
    public void deleteByPrefix(String prefix) {
        if (prefix == null || prefix.isEmpty()) {
            return;
        }
        for (String key : store.keySet()) {
            if (key.startsWith(prefix)) {
                store.remove(key);
            }
        }
    }

    @Override
    public boolean setIfAbsent(String key, String value, long ttlSeconds) {
        evictIfNeeded();
        long now = System.currentTimeMillis();
        long expireAt = ttlToExpireAt(ttlSeconds);
        AtomicBoolean acquired = new AtomicBoolean(false);
        store.compute(key, (k, existing) -> {
            if (existing == null || existing.isExpired(now)) {
                acquired.set(true);
                return CacheEntry.ofValue(value, expireAt);
            }
            return existing;
        });
        return acquired.get();
    }

    @Override
    public long increment(String key, long ttlSeconds) {
        evictIfNeeded();
        long now = System.currentTimeMillis();
        long expireAt = ttlToExpireAt(ttlSeconds);
        AtomicLong result = new AtomicLong(0);
        store.compute(key, (k, existing) -> {
            if (existing == null || existing.isExpired(now) || existing.counter == null) {
                CacheEntry fresh = CacheEntry.ofCounter(1L, expireAt);
                result.set(1L);
                return fresh;
            }
            result.set(existing.counter.incrementAndGet());
            return existing;
        });
        return result.get();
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
        CacheEntry entry = store.get(key);
        if (entry == null) {
            return 0L;
        }
        if (entry.expireAtMillis == Long.MAX_VALUE) {
            return -1L;
        }
        long remainMs = entry.expireAtMillis - System.currentTimeMillis();
        if (remainMs <= 0) {
            store.remove(key, entry);
            return 0L;
        }
        return (remainMs + 999L) / 1000L;
    }

    @Override
    public boolean isRedisActive() {
        return false;
    }

    @Scheduled(fixedDelay = 60000)
    public void cleanupExpired() {
        long now = System.currentTimeMillis();
        for (Map.Entry<String, CacheEntry> e : store.entrySet()) {
            if (e.getValue().isExpired(now)) {
                store.remove(e.getKey(), e.getValue());
            }
        }
    }

    private void evictIfNeeded() {
        if (store.size() < MAX_ENTRIES) {
            return;
        }
        cleanupExpired();
        if (store.size() >= MAX_ENTRIES) {
            int toRemove = store.size() / 5;
            int removed = 0;
            for (String key : store.keySet()) {
                store.remove(key);
                if (++removed >= toRemove) {
                    break;
                }
            }
        }
    }

    private long ttlToExpireAt(long ttlSeconds) {
        return ttlSeconds > 0 ? System.currentTimeMillis() + ttlSeconds * 1000L : Long.MAX_VALUE;
    }

    private static final class CacheEntry {
        final String value;
        final AtomicLong counter;
        final long expireAtMillis;

        private CacheEntry(String value, AtomicLong counter, long expireAtMillis) {
            this.value = value;
            this.counter = counter;
            this.expireAtMillis = expireAtMillis;
        }

        static CacheEntry ofValue(String value, long expireAtMillis) {
            return new CacheEntry(value, null, expireAtMillis);
        }

        static CacheEntry ofCounter(long initial, long expireAtMillis) {
            return new CacheEntry(null, new AtomicLong(initial), expireAtMillis);
        }

        boolean isExpired(long now) {
            return expireAtMillis != Long.MAX_VALUE && now >= expireAtMillis;
        }
    }
}
