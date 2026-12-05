package com.rural.tourism.controller;

import com.rural.tourism.annotation.RateLimit;
import com.rural.tourism.common.Result;
import com.rural.tourism.common.UserContext;
import com.rural.tourism.dto.LoginRequest;
import com.rural.tourism.dto.RegisterRequest;
import com.rural.tourism.dto.UpdateProfileRequest;
import com.rural.tourism.entity.SysUser;
import com.rural.tourism.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.Map;

@Tag(name = "认证与账号", description = "统一登录、注册及个人信息接口")
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @Operation(summary = "账号登录（带防爆破锁定保护）")
    @RateLimit(prefix = "auth:login", maxRequests = 30, windowSeconds = 60)
    @PostMapping("/login")
    public Result<Map<String, Object>> login(@Valid @RequestBody LoginRequest req) {
        return Result.ok(authService.login(req));
    }

    @Operation(summary = "游客账号注册")
    @RateLimit(prefix = "auth:register", maxRequests = 15, windowSeconds = 60)
    @PostMapping("/register")
    public Result<SysUser> register(@Valid @RequestBody RegisterRequest req) {
        return Result.ok(authService.register(req));
    }

    @Operation(summary = "获取当前登录用户信息")
    @GetMapping("/me")
    public Result<SysUser> me() {
        return Result.ok(authService.getCurrentUser(UserContext.getUserId()));
    }

    @Operation(summary = "修改当前用户资料")
    @PutMapping("/me")
    public Result<SysUser> updateProfile(@Valid @RequestBody UpdateProfileRequest req) {
        return Result.ok(authService.updateProfile(UserContext.getUserId(), req));
    }
}
