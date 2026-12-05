package com.rural.tourism.service;

import com.rural.tourism.cache.InMemoryCacheService;
import com.rural.tourism.common.BusinessException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LoginAttemptServiceTest {

    @Test
    void loginLock_fiveFailuresLocksAccount_andClearUnlocks() {
        InMemoryCacheService cache = new InMemoryCacheService();
        LoginAttemptService service = new LoginAttemptService(cache, 5, 15);

        for (int i = 1; i <= 4; i++) {
            service.assertNotLocked("zhangsan");
            assertEquals(i, service.recordFailure("zhangsan"));
        }
        assertEquals(1, service.getRemainingAttempts("zhangsan"));

        // 第 5 次失败触发锁定
        service.recordFailure("zhangsan");
        BusinessException locked = assertThrows(BusinessException.class,
                () -> service.assertNotLocked("zhangsan"));
        assertEquals(429, locked.getCode());

        // 登录成功清理后恢复
        service.clearFailures("zhangsan");
        assertDoesNotThrow(() -> service.assertNotLocked("zhangsan"));
        assertEquals(5, service.getRemainingAttempts("zhangsan"));
    }
}
