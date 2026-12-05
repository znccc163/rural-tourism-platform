package com.rural.tourism.aspect;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rural.tourism.annotation.AuditLog;
import com.rural.tourism.common.BusinessException;
import com.rural.tourism.common.UserContext;
import com.rural.tourism.entity.SysAuditLog;
import com.rural.tourism.service.AuditLogService;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.MDC;

import java.util.Collections;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuditLogAspectTest {

    @AfterEach
    void tearDown() {
        UserContext.clear();
        MDC.clear();
    }

    @Test
    void auditLog_success_recordsTraceAndMasksSensitiveFields() throws Throwable {
        AuditLogService auditLogService = mock(AuditLogService.class);
        AuditLogAspect aspect = new AuditLogAspect(auditLogService, new ObjectMapper());

        UserContext.set(1L, "admin", "ADMIN");
        MDC.put("traceId", "trace1234567890ab");

        ProceedingJoinPoint pjp = mock(ProceedingJoinPoint.class);
        MethodSignature sig = mock(MethodSignature.class);
        when(pjp.getSignature()).thenReturn(sig);
        when(sig.getParameterNames()).thenReturn(new String[]{"id", "payload"});
        Map<String, String> payload = Collections.singletonMap("password", "secret123");
        when(pjp.getArgs()).thenReturn(new Object[]{99L, payload});
        when(pjp.proceed()).thenReturn("done");

        AuditLog annotation = SampleAdmin.class.getDeclaredMethod("doAction", Long.class, Map.class)
                .getAnnotation(AuditLog.class);

        Object res = aspect.around(pjp, annotation);
        assertEquals("done", res);

        ArgumentCaptor<SysAuditLog> captor = ArgumentCaptor.forClass(SysAuditLog.class);
        verify(auditLogService).saveQuietly(captor.capture());
        SysAuditLog saved = captor.getValue();
        assertEquals("trace1234567890ab", saved.getTraceId());
        assertEquals(1L, saved.getAdminId());
        assertEquals("admin", saved.getAdminUsername());
        assertEquals("景点管理", saved.getModule());
        assertEquals("修改景点", saved.getAction());
        assertEquals("99", saved.getTargetId());
        assertEquals(1, saved.getStatus());
        assertFalse(saved.getRequestParams().contains("secret123"));
        assertTrue(saved.getRequestParams().contains("******"));
    }

    @Test
    void auditLog_exception_recordsFailureStatusAndErrorMessage() throws Throwable {
        AuditLogService auditLogService = mock(AuditLogService.class);
        AuditLogAspect aspect = new AuditLogAspect(auditLogService, new ObjectMapper());
        UserContext.set(1L, "admin", "ADMIN");

        ProceedingJoinPoint pjp = mock(ProceedingJoinPoint.class);
        MethodSignature sig = mock(MethodSignature.class);
        when(pjp.getSignature()).thenReturn(sig);
        when(sig.getParameterNames()).thenReturn(new String[]{});
        when(pjp.getArgs()).thenReturn(new Object[]{});
        when(pjp.proceed()).thenThrow(new BusinessException(400, "核销码无效"));

        AuditLog annotation = SampleAdmin.class.getDeclaredMethod("doAction", Long.class, Map.class)
                .getAnnotation(AuditLog.class);

        assertThrows(BusinessException.class, () -> aspect.around(pjp, annotation));

        ArgumentCaptor<SysAuditLog> captor = ArgumentCaptor.forClass(SysAuditLog.class);
        verify(auditLogService).saveQuietly(captor.capture());
        assertEquals(0, captor.getValue().getStatus());
        assertEquals("核销码无效", captor.getValue().getErrorMsg());
    }

    static class SampleAdmin {
        @AuditLog(module = "景点管理", action = "修改景点", targetType = "ScenicSpot")
        public String doAction(Long id, Map<String, String> payload) {
            return "done";
        }
    }
}
