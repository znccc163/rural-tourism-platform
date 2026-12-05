package com.rural.tourism.aspect;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rural.tourism.annotation.AuditLog;
import com.rural.tourism.common.ClientIpUtil;
import com.rural.tourism.common.Result;
import com.rural.tourism.common.UserContext;
import com.rural.tourism.entity.SysAuditLog;
import com.rural.tourism.service.AuditLogService;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.Map;

@Aspect
@Component
public class AuditLogAspect {

    private static final int MAX_PARAM_LENGTH = 1000;
    private static final int MAX_ERROR_LENGTH = 480;

    private final AuditLogService auditLogService;
    private final ObjectMapper objectMapper;

    public AuditLogAspect(AuditLogService auditLogService, ObjectMapper objectMapper) {
        this.auditLogService = auditLogService;
        this.objectMapper = objectMapper;
    }

    @Around("@annotation(auditLog)")
    public Object around(ProceedingJoinPoint joinPoint, AuditLog auditLog) throws Throwable {
        long startMs = System.currentTimeMillis();
        SysAuditLog entry = new SysAuditLog();
        entry.setTraceId(MDC.get("traceId"));
        entry.setAdminId(UserContext.getUserId());
        entry.setAdminUsername(UserContext.getUsername() != null ? UserContext.getUsername() : "admin");
        entry.setModule(auditLog.module());
        entry.setAction(auditLog.action());
        entry.setTargetType(auditLog.targetType());

        HttpServletRequest request = ClientIpUtil.currentRequest();
        if (request != null) {
            entry.setRequestMethod(request.getMethod());
            entry.setRequestUri(request.getRequestURI());
            entry.setClientIp(ClientIpUtil.getClientIp(request));
        }

        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        entry.setRequestParams(buildSafeParams(signature.getParameterNames(), joinPoint.getArgs()));
        entry.setTargetId(resolveTargetIdFromArgs(signature.getParameterNames(), joinPoint.getArgs()));

        Object result = null;
        try {
            result = joinPoint.proceed();
            entry.setStatus(1);
            if (entry.getTargetId() == null) {
                entry.setTargetId(resolveTargetIdFromResult(result));
            }
            return result;
        } catch (Throwable ex) {
            entry.setStatus(0);
            entry.setErrorMsg(truncate(ex.getMessage(), MAX_ERROR_LENGTH));
            throw ex;
        } finally {
            entry.setCostMs(System.currentTimeMillis() - startMs);
            auditLogService.saveQuietly(entry);
        }
    }

    private String buildSafeParams(String[] names, Object[] args) {
        if (args == null || args.length == 0) {
            return "{}";
        }
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < args.length; i++) {
            Object arg = args[i];
            if (arg instanceof ServletRequest || arg instanceof ServletResponse) {
                continue;
            }
            String key = (names != null && i < names.length) ? names[i] : "arg" + i;
            if (arg instanceof MultipartFile) {
                MultipartFile file = (MultipartFile) arg;
                Map<String, Object> meta = new LinkedHashMap<>();
                meta.put("fileName", file.getOriginalFilename());
                meta.put("size", file.getSize());
                map.put(key, meta);
            } else {
                map.put(key, arg);
            }
        }
        try {
            String json = objectMapper.writeValueAsString(map);
            json = json.replaceAll("(\"(?:password|token|secret)\"\\s*:\\s*\")[^\"]*(\")", "$1******$2");
            return truncate(json, MAX_PARAM_LENGTH);
        } catch (Exception e) {
            return "{\"unserializable\":true}";
        }
    }

    private String resolveTargetIdFromArgs(String[] names, Object[] args) {
        if (args == null) return null;
        for (int i = 0; i < args.length; i++) {
            String name = (names != null && i < names.length) ? names[i] : "";
            Object arg = args[i];
            if (("id".equals(name) || "spotId".equals(name)) && arg != null) {
                return String.valueOf(arg);
            }
            if (arg != null && arg.getClass().getSimpleName().contains("VerifyBookingRequest")) {
                try {
                    Method m = arg.getClass().getMethod("getVerifyCode");
                    Object val = m.invoke(arg);
                    if (val != null) return String.valueOf(val);
                } catch (Exception ignored) {
                    // ignore
                }
            }
        }
        return null;
    }

    private String resolveTargetIdFromResult(Object result) {
        Object payload = (result instanceof Result<?>) ? ((Result<?>) result).getData() : result;
        if (payload == null) {
            return null;
        }
        try {
            Method getId = payload.getClass().getMethod("getId");
            Object id = getId.invoke(payload);
            return id != null ? String.valueOf(id) : null;
        } catch (Exception ignored) {
            return null;
        }
    }

    private String truncate(String val, int maxLen) {
        if (val == null) return null;
        return val.length() <= maxLen ? val : val.substring(0, maxLen) + "...";
    }
}
