package com.rural.tourism.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rural.tourism.common.JwtUtil;
import com.rural.tourism.common.Result;
import com.rural.tourism.common.UserContext;
import io.jsonwebtoken.Claims;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

@Component
public class AuthInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(AuthInterceptor.class);

    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper;

    public AuthInterceptor(JwtUtil jwtUtil, ObjectMapper objectMapper) {
        this.jwtUtil = jwtUtil;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String uri = request.getRequestURI();
        String method = request.getMethod();

        // 公开只读接口放行（如果带了有效 token 也解析存入上下文，方便判断收藏状态）
        boolean isPublicGet = "GET".equalsIgnoreCase(method) && (
                uri.equals("/api/mp/home")
                        || uri.equals("/api/mp/recommendations")
                        || uri.equals("/api/mp/spots")
                        || uri.equals("/api/mp/spots/nearby")
                        || uri.matches("^/api/mp/spots/\\d+$")
                        || uri.matches("^/api/mp/spots/\\d+/reviews$")
        );

        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7).trim();
            try {
                Claims claims = jwtUtil.parseToken(token);
                Long userId = Long.valueOf(claims.getSubject());
                String username = claims.get("username", String.class);
                String role = claims.get("role", String.class);
                UserContext.set(userId, username, role);
            } catch (Exception e) {
                if (!isPublicGet) {
                    log.warn("无效或过期令牌访问拦截: method={}, uri={}", method, uri);
                    writeJson(response, 401, "登录已过期或令牌无效，请重新登录");
                    return false;
                }
            }
        } else {
            if (isPublicGet) {
                return true;
            }
            writeJson(response, 401, "请先登录后再操作");
            return false;
        }

        // 管理后台接口强校验 ADMIN 角色（防止普通用户越权访问）
        if (uri.startsWith("/api/admin/") && !"ADMIN".equals(UserContext.getRole())) {
            log.warn("非管理员越权访问拦截: userId={}, role={}, uri={}", UserContext.getUserId(), UserContext.getRole(), uri);
            writeJson(response, 403, "权限不足，仅管理员可访问");
            return false;
        }

        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        UserContext.clear();
    }

    private void writeJson(HttpServletResponse response, int code, String message) throws IOException {
        response.setStatus(200);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(Result.fail(code, message)));
    }
}
