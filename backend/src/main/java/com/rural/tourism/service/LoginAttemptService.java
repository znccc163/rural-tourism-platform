package com.rural.tourism.service;

import com.rural.tourism.cache.CacheService;
import com.rural.tourism.common.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 登录防爆破保护服务：连续输错密码达阈值后临时锁定账号
 */
@Service
public class LoginAttemptService {

    private static final Logger log = LoggerFactory.getLogger(LoginAttemptService.class);
    private static final String FAIL_PREFIX = "auth:login:fail:";
    private static final String LOCK_PREFIX = "auth:login:lock:";

    private final CacheService cacheService;
    private final int maxAttempts;
    private final int lockMinutes;

    public LoginAttemptService(CacheService cacheService,
                               @Value("${app.security.login-max-attempts:5}") int maxAttempts,
                               @Value("${app.security.login-lock-minutes:15}") int lockMinutes) {
        this.cacheService = cacheService;
        this.maxAttempts = Math.max(1, maxAttempts);
        this.lockMinutes = Math.max(1, lockMinutes);
    }

    public void assertNotLocked(String username) {
        String key = LOCK_PREFIX + normalize(username);
        if (cacheService.get(key) != null) {
            long remainSec = cacheService.getTtlSeconds(key);
            long remainMin = Math.max(1L, (remainSec + 59L) / 60L);
            throw new BusinessException(429, "密码连续错误次数过多，账号已暂时锁定，请 " + remainMin + " 分钟后再试");
        }
    }

    public int recordFailure(String username) {
        String clean = normalize(username);
        long windowSeconds = lockMinutes * 60L;
        long count = cacheService.increment(FAIL_PREFIX + clean, windowSeconds);
        if (count >= maxAttempts) {
            cacheService.set(LOCK_PREFIX + clean, "1", windowSeconds);
            cacheService.delete(FAIL_PREFIX + clean);
            log.warn("触发账号登录防爆破锁定: username={}, failCount={}, lockMinutes={}", clean, count, lockMinutes);
        }
        return (int) count;
    }

    public void clearFailures(String username) {
        String clean = normalize(username);
        cacheService.delete(FAIL_PREFIX + clean);
        cacheService.delete(LOCK_PREFIX + clean);
    }

    public int getRemainingAttempts(String username) {
        String clean = normalize(username);
        if (cacheService.get(LOCK_PREFIX + clean) != null) {
            return 0;
        }
        long fails = cacheService.getLong(FAIL_PREFIX + clean);
        return Math.max(0, maxAttempts - (int) fails);
    }

    private String normalize(String username) {
        return username == null ? "" : username.trim().toLowerCase();
    }
}
