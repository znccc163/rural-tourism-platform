package com.rural.tourism.annotation;

import java.lang.annotation.*;

/**
 * 管理员敏感操作审计日志注解
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface AuditLog {

    /** 所属业务模块（如：订单管理、景点管理） */
    String module();

    /** 具体操作动作（如：核销订单、下架景点） */
    String action();

    /** 目标对象类型（如：BookingOrder、ScenicSpot） */
    String targetType() default "";
}
