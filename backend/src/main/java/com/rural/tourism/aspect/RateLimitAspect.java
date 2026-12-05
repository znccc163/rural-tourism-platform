package com.rural.tourism.aspect;

import com.rural.tourism.annotation.RateLimit;
import com.rural.tourism.cache.CacheService;
import com.rural.tourism.common.BusinessException;
import com.rural.tourism.common.ClientIpUtil;
import com.rural.tourism.common.UserContext;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import javax.servlet.http.HttpServletRequest;

@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RateLimitAspect {

    private static final Logger log = LoggerFactory.getLogger(RateLimitAspect.class);

    private final CacheService cacheService;

    public RateLimitAspect(CacheService cacheService) {
        this.cacheService = cacheService;
    }

    @Around("@annotation(rateLimit)")
    public Object around(ProceedingJoinPoint joinPoint, RateLimit rateLimit) throws Throwable {
        HttpServletRequest request = ClientIpUtil.currentRequest();
        String subject;
        if (rateLimit.byUser() && UserContext.getUserId() != null) {
            subject = "u:" + UserContext.getUserId();
        } else {
            subject = "ip:" + ClientIpUtil.getClientIp(request);
        }

        String key = "rl:" + rateLimit.prefix() + ":" + subject;
        long count = cacheService.increment(key, rateLimit.windowSeconds());
        if (count > rateLimit.maxRequests()) {
            log.warn("触发接口限流: key={}, count={}, limit={}/{}s",
                    key, count, rateLimit.maxRequests(), rateLimit.windowSeconds());
            throw new BusinessException(429, "操作过于频繁，请稍后再试");
        }
        return joinPoint.proceed();
    }
}
