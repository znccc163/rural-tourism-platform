package com.rural.tourism.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rural.tourism.cache.CacheService;
import com.rural.tourism.common.BusinessException;
import com.rural.tourism.dto.CreateBookingRequest;
import com.rural.tourism.entity.BookingOrder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * 预约下单服务端防重提交与幂等保护服务：
 * 1. 支持显式幂等键（X-Idempotency-Key / /bookings/token 令牌）：并发抢锁拦截 + 成功后幂等返回原订单
 * 2. 未携带幂等键时自动启用请求指纹短窗口（3秒）防连续重复点击保护，异常失败时自动释放
 */
@Service
public class IdempotencyService {

    private static final Logger log = LoggerFactory.getLogger(IdempotencyService.class);
    private static final long ISSUED_TTL_SECONDS = 600L;
    private static final long LOCK_TTL_SECONDS = 30L;
    private static final long DONE_TTL_SECONDS = 600L;
    private static final long FINGERPRINT_TTL_SECONDS = 3L;

    private final CacheService cacheService;
    private final ObjectMapper objectMapper;

    public IdempotencyService(CacheService cacheService, ObjectMapper objectMapper) {
        this.cacheService = cacheService;
        this.objectMapper = objectMapper;
    }

    public String issueBookingToken(Long userId) {
        String token = UUID.randomUUID().toString().replace("-", "");
        cacheService.set("idem:issued:" + userId + ":" + token, "1", ISSUED_TTL_SECONDS);
        return token;
    }

    public BookingOrder executeBooking(Long userId,
                                       String idempotencyKey,
                                       CreateBookingRequest req,
                                       Supplier<BookingOrder> action) {
        String cleanKey = idempotencyKey != null ? idempotencyKey.trim() : "";
        if (!cleanKey.isEmpty()) {
            return executeWithKey(userId, cleanKey, action);
        }
        return executeWithFingerprint(userId, req, action);
    }

    private BookingOrder executeWithKey(Long userId, String key, Supplier<BookingOrder> action) {
        String lockKey = "idem:lock:" + userId + ":" + key;
        String doneKey = "idem:done:" + userId + ":" + key;
        String issuedKey = "idem:issued:" + userId + ":" + key;

        if (!cacheService.setIfAbsent(lockKey, "1", LOCK_TTL_SECONDS)) {
            throw new BusinessException(400, "预约请求正在处理中，请勿重复提交");
        }
        try {
            String cachedJson = cacheService.get(doneKey);
            if (cachedJson != null) {
                log.info("命中预约幂等缓存，直接返回已创建订单: userId={}, key={}", userId, key);
                return objectMapper.readValue(cachedJson, BookingOrder.class);
            }

            BookingOrder order = action.get();
            cacheService.set(doneKey, objectMapper.writeValueAsString(order), DONE_TTL_SECONDS);
            cacheService.delete(issuedKey);
            return order;
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("幂等处理预约请求失败", ex);
        } finally {
            cacheService.delete(lockKey);
        }
    }

    private BookingOrder executeWithFingerprint(Long userId, CreateBookingRequest req, Supplier<BookingOrder> action) {
        String fpKey = "idem:fp:" + buildFingerprint(userId, req);
        if (!cacheService.setIfAbsent(fpKey, "1", FINGERPRINT_TTL_SECONDS)) {
            throw new BusinessException(400, "请勿短时间内重复提交相同的预约请求");
        }
        try {
            return action.get();
        } catch (RuntimeException ex) {
            // 业务失败（如余量不足/参数错误）时立即释放指纹锁，避免阻塞用户修正后重试
            cacheService.delete(fpKey);
            throw ex;
        }
    }

    private String buildFingerprint(Long userId, CreateBookingRequest req) {
        String raw = userId + "|"
                + req.getScheduleId() + "|"
                + req.getVisitorCount() + "|"
                + safeTrim(req.getContactName()) + "|"
                + safeTrim(req.getContactPhone()) + "|"
                + safeTrim(req.getRemark());
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf(raw.hashCode());
        }
    }

    private String safeTrim(String s) {
        return s == null ? "" : s.trim();
    }
}
