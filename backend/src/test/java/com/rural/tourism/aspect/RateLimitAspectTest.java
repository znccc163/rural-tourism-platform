package com.rural.tourism.aspect;

import com.rural.tourism.annotation.RateLimit;
import com.rural.tourism.cache.InMemoryCacheService;
import com.rural.tourism.common.BusinessException;
import com.rural.tourism.common.UserContext;
import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RateLimitAspectTest {

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void rateLimit_exceedingThreshold_throws429() throws Throwable {
        RateLimitAspect aspect = new RateLimitAspect(new InMemoryCacheService());
        ProceedingJoinPoint pjp = mock(ProceedingJoinPoint.class);
        when(pjp.proceed()).thenReturn("ok");

        RateLimit limit = SampleEndpoint.class.getDeclaredMethod("limitedMethod").getAnnotation(RateLimit.class);
        UserContext.set(42L, "zhangsan", "USER");

        assertEquals("ok", aspect.around(pjp, limit));
        assertEquals("ok", aspect.around(pjp, limit));
        BusinessException ex = assertThrows(BusinessException.class, () -> aspect.around(pjp, limit));
        assertEquals(429, ex.getCode());
    }

    static class SampleEndpoint {
        @RateLimit(prefix = "test:limit", maxRequests = 2, windowSeconds = 60, byUser = true)
        public String limitedMethod() {
            return "ok";
        }
    }
}
