package com.rural.tourism.service;

import com.rural.tourism.cache.InMemoryCacheService;
import com.rural.tourism.common.BusinessException;
import com.rural.tourism.common.JwtUtil;
import com.rural.tourism.dto.LoginRequest;
import com.rural.tourism.entity.SysUser;
import com.rural.tourism.mapper.SysUserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private SysUserMapper userMapper;

    private BCryptPasswordEncoder encoder;
    private LoginAttemptService loginAttemptService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        encoder = new BCryptPasswordEncoder();
        loginAttemptService = new LoginAttemptService(new InMemoryCacheService(), 5, 15);
        JwtUtil jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "secret", "UnitTestJwtSecretKeyThatIsLongEnoughForHmacSha256!");
        ReflectionTestUtils.setField(jwtUtil, "expireHours", 24L);
        authService = new AuthService(userMapper, jwtUtil, encoder, loginAttemptService);
    }

    @Test
    void login_wrongPasswordFiveTimes_locksAccount() {
        SysUser user = new SysUser();
        user.setId(2L);
        user.setUsername("zhangsan");
        user.setPassword(encoder.encode("123456"));
        user.setRole("USER");
        user.setStatus(1);
        when(userMapper.selectOne(any())).thenReturn(user);

        LoginRequest req = new LoginRequest();
        req.setUsername("zhangsan");
        req.setPassword("wrong");

        for (int i = 0; i < 4; i++) {
            BusinessException ex = assertThrows(BusinessException.class, () -> authService.login(req));
            assertEquals(400, ex.getCode());
        }
        BusinessException fifth = assertThrows(BusinessException.class, () -> authService.login(req));
        assertEquals(429, fifth.getCode());

        // 锁定期间即使输入正确密码也应拦截
        req.setPassword("123456");
        BusinessException locked = assertThrows(BusinessException.class, () -> authService.login(req));
        assertEquals(429, locked.getCode());
    }

    @Test
    void login_legacyPlaintext_upgradesToBcryptOnSuccess() {
        SysUser user = new SysUser();
        user.setId(1L);
        user.setUsername("admin");
        user.setPassword("123456");
        user.setRole("ADMIN");
        user.setStatus(1);
        when(userMapper.selectOne(any())).thenReturn(user);

        LoginRequest req = new LoginRequest();
        req.setUsername("admin");
        req.setPassword("123456");

        Map<String, Object> res = authService.login(req);
        assertNotNull(res.get("token"));
        verify(userMapper, times(1)).updateById(argThat(u ->
                u.getId().equals(1L) && u.getPassword() != null && u.getPassword().startsWith("$2")
        ));
    }
}
