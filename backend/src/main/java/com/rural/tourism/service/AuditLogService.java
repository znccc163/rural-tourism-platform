package com.rural.tourism.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.rural.tourism.entity.SysAuditLog;
import com.rural.tourism.mapper.SysAuditLogMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class AuditLogService {

    private static final Logger log = LoggerFactory.getLogger(AuditLogService.class);

    private final SysAuditLogMapper auditLogMapper;

    public AuditLogService(SysAuditLogMapper auditLogMapper) {
        this.auditLogMapper = auditLogMapper;
    }

    public void saveQuietly(SysAuditLog entry) {
        try {
            auditLogMapper.insert(entry);
        } catch (Exception ex) {
            // 审计日志写库异常不应阻塞主业务，仅记录告警
            log.warn("保存操作审计日志失败: module={}, action={}, err={}",
                    entry.getModule(), entry.getAction(), ex.getMessage());
        }
    }

    public Page<SysAuditLog> pageLogs(String module, String keyword, Integer status, int page, int size) {
        String cleanModule = module != null ? module.trim() : null;
        String cleanKeyword = keyword != null ? keyword.trim() : null;
        LambdaQueryWrapper<SysAuditLog> wrapper = new LambdaQueryWrapper<SysAuditLog>()
                .eq(cleanModule != null && !cleanModule.isEmpty(), SysAuditLog::getModule, cleanModule)
                .eq(status != null, SysAuditLog::getStatus, status)
                .and(cleanKeyword != null && !cleanKeyword.isEmpty(), w -> w
                        .like(SysAuditLog::getAdminUsername, cleanKeyword)
                        .or().like(SysAuditLog::getAction, cleanKeyword)
                        .or().like(SysAuditLog::getTargetId, cleanKeyword)
                        .or().like(SysAuditLog::getTraceId, cleanKeyword))
                .orderByDesc(SysAuditLog::getId);
        return auditLogMapper.selectPage(new Page<>(Math.max(1, page), Math.min(Math.max(1, size), 100)), wrapper);
    }
}
