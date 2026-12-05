package com.rural.tourism.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.rural.tourism.common.BusinessException;
import com.rural.tourism.common.JwtUtil;
import com.rural.tourism.dto.LoginRequest;
import com.rural.tourism.dto.RegisterRequest;
import com.rural.tourism.dto.UpdateProfileRequest;
import com.rural.tourism.entity.SysUser;
import com.rural.tourism.mapper.SysUserMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final SysUserMapper userMapper;
    private final JwtUtil jwtUtil;
    private final BCryptPasswordEncoder passwordEncoder;
    private final LoginAttemptService loginAttemptService;

    public AuthService(SysUserMapper userMapper,
                       JwtUtil jwtUtil,
                       BCryptPasswordEncoder passwordEncoder,
                       LoginAttemptService loginAttemptService) {
        this.userMapper = userMapper;
        this.jwtUtil = jwtUtil;
        this.passwordEncoder = passwordEncoder;
        this.loginAttemptService = loginAttemptService;
    }

    public Map<String, Object> login(LoginRequest req) {
        String cleanUsername = req.getUsername().trim();
        loginAttemptService.assertNotLocked(cleanUsername);

        SysUser user = userMapper.selectOne(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, cleanUsername)
        );
        if (user == null) {
            recordFailAndThrow(cleanUsername);
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BusinessException(403, "该账号已被禁用，请联系管理员");
        }

        boolean isBcrypt = user.getPassword() != null && (
                user.getPassword().startsWith("$2a$")
                        || user.getPassword().startsWith("$2b$")
                        || user.getPassword().startsWith("$2y$")
        );
        boolean matched = isBcrypt
                ? passwordEncoder.matches(req.getPassword(), user.getPassword())
                : req.getPassword().equals(user.getPassword());

        if (!matched) {
            recordFailAndThrow(cleanUsername);
        }

        loginAttemptService.clearFailures(cleanUsername);

        // 平滑将历史演示明文密码自动升级为 BCrypt 密文
        if (!isBcrypt) {
            SysUser upgrade = new SysUser();
            upgrade.setId(user.getId());
            upgrade.setPassword(passwordEncoder.encode(req.getPassword()));
            userMapper.updateById(upgrade);
            log.info("已平滑升级用户密码为 BCrypt 存储: username={}", cleanUsername);
        }

        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), user.getRole());
        Map<String, Object> data = new HashMap<>();
        data.put("token", token);
        data.put("user", user);
        return data;
    }

    public SysUser register(RegisterRequest req) {
        String cleanUsername = req.getUsername().trim();
        Long exists = userMapper.selectCount(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, cleanUsername)
        );
        if (exists != null && exists > 0) {
            throw new BusinessException(400, "该账号已被注册，请换一个试试");
        }

        SysUser user = new SysUser();
        user.setUsername(cleanUsername);
        user.setPassword(passwordEncoder.encode(req.getPassword()));
        user.setNickname(req.getNickname().trim());
        user.setPhone(req.getPhone() != null ? req.getPhone().trim() : null);
        user.setRole("USER");
        user.setStatus(1);
        userMapper.insert(user);
        return user;
    }

    public SysUser getCurrentUser(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(404, "用户不存在");
        }
        return user;
    }

    public SysUser updateProfile(Long userId, UpdateProfileRequest req) {
        SysUser user = getCurrentUser(userId);
        SysUser update = new SysUser();
        update.setId(user.getId());
        update.setNickname(req.getNickname().trim());
        if (req.getPhone() != null) {
            update.setPhone(req.getPhone().trim());
        }
        userMapper.updateById(update);
        return userMapper.selectById(userId);
    }

    private void recordFailAndThrow(String username) {
        loginAttemptService.recordFailure(username);
        loginAttemptService.assertNotLocked(username);
        int remain = loginAttemptService.getRemainingAttempts(username);
        throw new BusinessException(400, "账号或密码错误（剩余可尝试次数：" + remain + "）");
    }
}
