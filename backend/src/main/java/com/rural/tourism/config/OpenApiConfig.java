package com.rural.tourism.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Knife4j / OpenAPI 3 在线接口文档配置（访问路径：/doc.html 或 /swagger-ui.html）
 */
@Configuration
public class OpenApiConfig {

    private static final String SECURITY_SCHEME_NAME = "BearerAuth";

    @Bean
    public OpenAPI ruralTourismOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("本地乡村旅游预约平台 · RESTful API 文档")
                        .description("涵盖统一认证、小程序游览预约、地图导览、Item-CF 个性化推荐及管理后台运维与审计接口。")
                        .version("v2.0.0")
                        .contact(new Contact().name("Rural Tourism Platform Team")))
                .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME_NAME))
                .components(new Components()
                        .addSecuritySchemes(SECURITY_SCHEME_NAME, new SecurityScheme()
                                .name("Authorization")
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("登录后将返回的 token 填入此处（无需手动加 Bearer 前缀）")));
    }
}
