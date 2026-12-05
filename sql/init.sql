-- ============================================================================
-- 基于微信小程序的本地乡村旅游预约平台 - 数据库初始化脚本
-- 数据库：MySQL 8.0+ / 字符集：utf8mb4
-- ============================================================================

CREATE DATABASE IF NOT EXISTS `rural_tourism`
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_0900_ai_ci;

USE `rural_tourism`;

-- ----------------------------------------------------------------------------
-- 1. 用户与管理员表（统一认证，通过 role 区分游客与管理员）
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `sys_user`;
CREATE TABLE `sys_user` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `username`    VARCHAR(50)  NOT NULL COMMENT '登录账号',
  `password`    VARCHAR(128) NOT NULL COMMENT '登录密码（开发阶段后续使用BCrypt加密）',
  `openid`      VARCHAR(64)  DEFAULT NULL COMMENT '微信OpenID（小程序快捷登录预留）',
  `nickname`    VARCHAR(50)  NOT NULL COMMENT '昵称',
  `phone`       VARCHAR(20)  DEFAULT NULL COMMENT '手机号',
  `avatar`      VARCHAR(255) DEFAULT NULL COMMENT '头像URL',
  `role`        VARCHAR(20)  NOT NULL DEFAULT 'USER' COMMENT '角色：USER-游客，ADMIN-管理员',
  `status`      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：1-正常，0-禁用',
  `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`),
  UNIQUE KEY `uk_openid` (`openid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户与管理员表';

-- ----------------------------------------------------------------------------
-- 2. 景点分类表
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `scenic_category`;
CREATE TABLE `scenic_category` (
  `id`          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `name`        VARCHAR(30) NOT NULL COMMENT '分类名称（如田园采摘、特色民宿）',
  `icon`        VARCHAR(255) DEFAULT NULL COMMENT '分类图标URL',
  `sort_order`  INT         NOT NULL DEFAULT 0 COMMENT '排序值（越小越靠前）',
  `status`      TINYINT     NOT NULL DEFAULT 1 COMMENT '状态：1-启用，0-停用',
  `create_time` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_category_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='乡村景点分类表';

-- ----------------------------------------------------------------------------
-- 3. 乡村景点信息表
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `scenic_spot`;
CREATE TABLE `scenic_spot` (
  `id`          BIGINT         NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `category_id` BIGINT         NOT NULL COMMENT '所属分类ID',
  `name`        VARCHAR(100)   NOT NULL COMMENT '景点/农庄名称',
  `cover_img`   VARCHAR(255)   NOT NULL COMMENT '封面图URL',
  `images`      TEXT           DEFAULT NULL COMMENT '详情轮播图（JSON数组字符串）',
  `address`     VARCHAR(255)   NOT NULL COMMENT '详细地址',
  `latitude`    DECIMAL(10, 6) DEFAULT 30.259244 COMMENT '纬度（地图导览用）',
  `longitude`   DECIMAL(10, 6) DEFAULT 120.129021 COMMENT '经度（地图导览用）',
  `open_time`   VARCHAR(100)   NOT NULL DEFAULT '08:30-17:30' COMMENT '开放时间说明',
  `price`       DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '参考门票/体验价（0表示免费预约）',
  `phone`       VARCHAR(20)    DEFAULT NULL COMMENT '咨询电话',
  `summary`     VARCHAR(255)   DEFAULT NULL COMMENT '一句话简介',
  `description` TEXT           DEFAULT NULL COMMENT '详细图文介绍',
  `view_count`  INT            NOT NULL DEFAULT 0 COMMENT '浏览量',
  `status`      TINYINT        NOT NULL DEFAULT 1 COMMENT '状态：1-上架，0-下架',
  `create_time` DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_category_status` (`category_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='乡村景点信息表';

-- ----------------------------------------------------------------------------
-- 4. 分时段预约名额表（防超卖核心库存表）
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `scenic_schedule`;
CREATE TABLE `scenic_schedule` (
  `id`           BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `spot_id`      BIGINT      NOT NULL COMMENT '景点ID',
  `play_date`    DATE        NOT NULL COMMENT '游玩日期',
  `time_slot`    VARCHAR(30) NOT NULL COMMENT '时段描述（如：上午场 08:30-12:00）',
  `total_count`  INT         NOT NULL DEFAULT 50 COMMENT '该时段最大接待名额',
  `remain_count` INT         NOT NULL DEFAULT 50 COMMENT '当前剩余可预约名额',
  `status`       TINYINT     NOT NULL DEFAULT 1 COMMENT '状态：1-可预约，0-关闭预约',
  `create_time`  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time`  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_spot_date_slot` (`spot_id`, `play_date`, `time_slot`),
  KEY `idx_play_date` (`play_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='景点分时段预约名额表';

-- ----------------------------------------------------------------------------
-- 5. 预约订单表（核心业务流转表）
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `booking_order`;
CREATE TABLE `booking_order` (
  `id`            BIGINT         NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `order_no`      VARCHAR(32)    NOT NULL COMMENT '唯一预约单号（如 RT202612050001）',
  `user_id`       BIGINT         NOT NULL COMMENT '预约用户ID',
  `spot_id`       BIGINT         NOT NULL COMMENT '景点ID',
  `schedule_id`   BIGINT         NOT NULL COMMENT '时段名额ID',
  `play_date`     DATE           NOT NULL COMMENT '预约游玩日期（冗余字段便于统计）',
  `time_slot`     VARCHAR(30)    NOT NULL COMMENT '预约时段（冗余字段）',
  `visitor_count` INT            NOT NULL DEFAULT 1 COMMENT '预约人数（1~10）',
  `total_amount`  DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '预计总费用（单价*人数）',
  `contact_name`  VARCHAR(50)    NOT NULL COMMENT '联系人姓名',
  `contact_phone` VARCHAR(20)    NOT NULL COMMENT '联系人手机号',
  `remark`        VARCHAR(255)   DEFAULT NULL COMMENT '游客备注',
  `verify_code`   VARCHAR(16)    NOT NULL COMMENT '8位唯一电子核销码（用于生成核销二维码）',
  `status`        TINYINT        NOT NULL DEFAULT 0 COMMENT '订单状态：0-待核销，1-已完成，2-已取消，3-已过期',
  `verify_time`   DATETIME       DEFAULT NULL COMMENT '实际核销时间',
  `cancel_time`   DATETIME       DEFAULT NULL COMMENT '取消时间',
  `cancel_reason` VARCHAR(200)   DEFAULT NULL COMMENT '取消原因',
  `create_time`   DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '下单时间',
  `update_time`   DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_no` (`order_no`),
  UNIQUE KEY `uk_verify_code` (`verify_code`),
  KEY `idx_user_status` (`user_id`, `status`),
  KEY `idx_spot_date` (`spot_id`, `play_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='乡村旅游预约订单表';

-- ----------------------------------------------------------------------------
-- 6. 游玩评价表（仅已完成核销的订单允许评价，且一单限评一次）
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `spot_review`;
CREATE TABLE `spot_review` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `order_id`    BIGINT       NOT NULL COMMENT '关联预约订单ID',
  `user_id`     BIGINT       NOT NULL COMMENT '评价用户ID',
  `spot_id`     BIGINT       NOT NULL COMMENT '景点ID',
  `rating`      TINYINT      NOT NULL DEFAULT 5 COMMENT '评分：1~5星',
  `content`     VARCHAR(500) NOT NULL COMMENT '评价内容',
  `images`      TEXT         DEFAULT NULL COMMENT '评价配图（JSON数组字符串）',
  `status`      TINYINT      NOT NULL DEFAULT 1 COMMENT '审核状态：1-显示，0-隐藏',
  `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '评价时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_id` (`order_id`),
  KEY `idx_spot_status` (`spot_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='景点游玩评价表';

-- ----------------------------------------------------------------------------
-- 7. 用户收藏表
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `user_favorite`;
CREATE TABLE `user_favorite` (
  `id`          BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id`     BIGINT   NOT NULL COMMENT '用户ID',
  `spot_id`     BIGINT   NOT NULL COMMENT '景点ID',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '收藏时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_spot` (`user_id`, `spot_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户收藏景点表';

-- ----------------------------------------------------------------------------
-- 8. 首页轮播图与系统公告表
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `sys_banner_notice`;
CREATE TABLE `sys_banner_notice` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `type`        TINYINT      NOT NULL COMMENT '类型：1-首页轮播图，2-系统公告',
  `title`       VARCHAR(100) NOT NULL COMMENT '标题',
  `image_url`   VARCHAR(255) DEFAULT NULL COMMENT '轮播图图片URL（type=1时必填）',
  `content`     TEXT         DEFAULT NULL COMMENT '公告详情（type=2时使用）',
  `spot_id`     BIGINT       DEFAULT NULL COMMENT '关联跳转景点ID（可选）',
  `sort_order`  INT          NOT NULL DEFAULT 0 COMMENT '排序值',
  `status`      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：1-启用，0-停用',
  `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_type_status` (`type`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='首页轮播图与系统公告表';

-- ----------------------------------------------------------------------------
-- 9. 管理员操作审计日志表
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `sys_audit_log`;
CREATE TABLE `sys_audit_log` (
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

-- ============================================================================
-- 初始化演示数据（初始密码明文均为 123456，后续接入 Spring Security / BCrypt）
-- ============================================================================

INSERT INTO `sys_user` (`username`, `password`, `nickname`, `phone`, `role`, `status`) VALUES
('admin', '123456', '平台管理员', '13800000000', 'ADMIN', 1),
('zhangsan', '123456', '爱旅游的小张', '13800138001', 'USER', 1),
('lisi', '123456', '周末去哪儿', '13800138002', 'USER', 1);

INSERT INTO `scenic_category` (`name`, `sort_order`, `status`) VALUES
('田园采摘', 1, 1),
('农家体验', 2, 1),
('山水观光', 3, 1),
('乡村露营', 4, 1);

INSERT INTO `scenic_spot` (`category_id`, `name`, `cover_img`, `address`, `latitude`, `longitude`, `open_time`, `price`, `phone`, `summary`, `description`, `view_count`, `status`) VALUES
(1, '青溪生态草莓采摘园', '/static/images/spot1.jpg', '本市青溪镇红星村3组', 30.289500, 120.068200, '08:30-17:00', 38.00, '0571-88001001', '有机红颜草莓现摘现吃，亲子周末首选', '园区占地80亩，采用绿色无公害种植方式，支持家庭亲子入园采摘体验，免费提供采摘篮。', 320, 1),
(2, '云谷百年古村农家乐', '/static/images/spot2.jpg', '本市云谷乡古槐村88号', 30.214800, 120.095600, '09:00-20:00', 68.00, '0571-88001002', '柴火灶土菜 + 传统石磨豆浆手工体验', '保留明清古宅风貌，游客可预约体验古法磨豆浆、打糍粑，品尝当地散养土鸡与时令山野菜。', 512, 1),
(3, '竹海梯田生态观光区', '/static/images/spot3.jpg', '本市南山镇翠竹村', 30.186400, 120.148900, '08:00-17:30', 0.00, '0571-88001003', '万亩翠竹与高山梯田，免费实名分时预约入园', '春季观油菜花海，夏季避暑听竹涛，秋季赏金色稻浪，提供观景栈道与免费乡村停车场。', 890, 1),
(4, '星野溪畔稻田露营地', '/static/images/spot4.jpg', '本市清河村滨水绿道旁', 30.241200, 120.032400, '10:00-21:00', 99.00, '0571-88001004', '拎包入住轻奢天幕营位，傍晚围炉煮茶', '配备独立天幕营位、干净卫浴与夜间照明，限制每日接待营位数量以保证安静舒适的露营环境。', 415, 1);

-- 为 4 个景点生成未来 3 天的上午/下午场排班名额（动态基于当前日期）
INSERT INTO `scenic_schedule` (`spot_id`, `play_date`, `time_slot`, `total_count`, `remain_count`, `status`) VALUES
(1, CURDATE(), '上午场 08:30-12:00', 30, 28, 1),
(1, CURDATE(), '下午场 13:30-17:00', 30, 30, 1),
(1, DATE_ADD(CURDATE(), INTERVAL 1 DAY), '上午场 08:30-12:00', 30, 30, 1),
(1, DATE_ADD(CURDATE(), INTERVAL 1 DAY), '下午场 13:30-17:00', 30, 30, 1),
(2, CURDATE(), '上午场 09:00-13:00', 40, 36, 1),
(2, DATE_ADD(CURDATE(), INTERVAL 1 DAY), '上午场 09:00-13:00', 40, 40, 1),
(3, CURDATE(), '上午场 08:00-12:00', 100, 95, 1),
(3, CURDATE(), '下午场 13:00-17:30', 100, 100, 1),
(4, CURDATE(), '全天营位 10:00-21:00', 15, 13, 1),
(4, DATE_ADD(CURDATE(), INTERVAL 1 DAY), '全天营位 10:00-21:00', 15, 15, 1);

INSERT INTO `sys_banner_notice` (`type`, `title`, `image_url`, `content`, `spot_id`, `sort_order`, `status`) VALUES
(1, '冬季草莓采摘季开启，提前预约享优惠', '/static/images/banner1.jpg', NULL, 1, 1, 1),
(1, '竹海梯田免费开放，请提前线上分时预约', '/static/images/banner2.jpg', NULL, 3, 2, 1),
(2, '关于周末节假日错峰出行的温馨提示', NULL, '周末上午为乡村景点入园高峰，建议提前1天通过小程序完成分时段预约，入园时出示预约核销码即可快速通行。', NULL, 1, 1);
