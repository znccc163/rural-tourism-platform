package com.rural.tourism.annotation;

import java.lang.annotation.*;

/**
 * 声明式接口限流注解（基于时间窗口计数器，支持按用户或客户端 IP 限流）
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RateLimit {

    /** 限流键前缀 */
    String prefix();

    /** 时间窗口内允许的最大请求数 */
    int maxRequests() default 60;

    /** 时间窗口长度（秒） */
    int windowSeconds() default 60;

    /** 是否按登录用户ID限流（否则按客户端IP限流） */
    boolean byUser() default false;
}
