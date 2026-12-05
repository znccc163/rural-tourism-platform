-- ============================================================================
-- v3 企业级架构升级脚本（在已有 rural_tourism 数据库上直接运行，不清空现有数据）
-- 新增：管理员操作审计日志表 sys_audit_log
-- ============================================================================

USE `rural_tourism`;

CREATE TABLE IF NOT EXISTS `sys_audit_log` (
  `id`             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `trace_id`       VARCHAR(32)  DEFAULT NULL COMMENT '请求追踪ID',
  `admin_id`       BIGINT       DEFAULT NULL COMMENT '操作管理员ID',
  `admin_username` VARCHAR(50)  DEFAULT NULL COMMENT '管理员账号',
  `module`         VARCHAR(50)  NOT NULL COMMENT '操作模块',
  `action`         VARCHAR(50)  NOT NULL COMMENT '操作动作',
  `target_type`    VARCHAR(50)  DEFAULT NULL COMMENT '目标对象类型',
  `target_id`      VARCHAR(64)  DEFAULT NULL COMMENT '目标对象ID/业务单号',
  `request_method` VARCHAR(10)  DEFAULT NULL COMMENT 'HTTP请求方法',
  `request_uri`    VARCHAR(255) DEFAULT NULL COMMENT '请求路径',
  `request_params` TEXT         DEFAULT NULL COMMENT '请求参数摘要（已脱敏）',
  `client_ip`      VARCHAR(64)  DEFAULT NULL COMMENT '客户端IP',
  `status`         TINYINT      NOT NULL DEFAULT 1 COMMENT '执行状态：1-成功，0-失败',
  `error_msg`      VARCHAR(500) DEFAULT NULL COMMENT '异常说明（失败时记录）',
  `cost_ms`        BIGINT       NOT NULL DEFAULT 0 COMMENT '执行耗时(ms)',
  `create_time`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
  PRIMARY KEY (`id`),
  KEY `idx_admin_time` (`admin_id`, `create_time`),
  KEY `idx_module_time` (`module`, `create_time`),
  KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='管理员操作审计日志表';
