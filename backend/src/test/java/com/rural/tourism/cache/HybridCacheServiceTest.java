package com.rural.tourism.cache;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.Iterator;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class HybridCacheServiceTest {

    @Test
    void hybridCache_whenRedisUnavailable_fallsBackToInMemoryGracefully() {
        StringRedisTemplate brokenRedis = mock(StringRedisTemplate.class);
        when(brokenRedis.execute(ArgumentMatchers.<RedisCallback<String>>any()))
                .thenThrow(new RedisConnectionFailureException("Redis connection refused"));

        InMemoryCacheService memory = new InMemoryCacheService();
        HybridCacheService hybrid = new HybridCacheService(providerOf(brokenRedis), memory, true, 60);
        hybrid.init();

        assertFalse(hybrid.isRedisActive());
        hybrid.set("k1", "v1", 60);
        assertEquals("v1", hybrid.get("k1"));
        assertTrue(hybrid.setIfAbsent("lock1", "1", 10));
        assertFalse(hybrid.setIfAbsent("lock1", "1", 10));
        assertEquals(1L, hybrid.increment("cnt1", 10));
        assertEquals(2L, hybrid.increment("cnt1", 10));
    }

    @Test
    void hybridCache_whenRedisDisabled_usesInMemoryDirectly() {
        InMemoryCacheService memory = new InMemoryCacheService();
        HybridCacheService hybrid = new HybridCacheService(emptyProvider(), memory, false, 60);
        hybrid.init();

        assertFalse(hybrid.isRedisActive());
        hybrid.set("rec:user:1:4", "[1,2]", 120);
        assertEquals("[1,2]", hybrid.get("rec:user:1:4"));
        hybrid.deleteByPrefix("rec:user:1:");
        assertNull(hybrid.get("rec:user:1:4"));
    }

    private <T> ObjectProvider<T> providerOf(T instance) {
        return new ObjectProvider<T>() {
            @Override public T getObject(Object... args) { return instance; }
            @Override public T getIfAvailable() { return instance; }
            @Override public T getIfUnique() { return instance; }
            @Override public T getObject() { return instance; }
            @Override public Iterator<T> iterator() { return Stream.of(instance).iterator(); }
        };
    }

    private <T> ObjectProvider<T> emptyProvider() {
        return new ObjectProvider<T>() {
            @Override public T getObject(Object... args) { return null; }
            @Override public T getIfAvailable() { return null; }
            @Override public T getIfUnique() { return null; }
            @Override public T getObject() { return null; }
            @Override public Iterator<T> iterator() { return Stream.<T>empty().iterator(); }
        };
    }
}
