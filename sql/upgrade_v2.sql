-- ============================================================================
-- v2 亮点升级脚本（在已有 rural_tourism 数据库上直接运行，不清空现有数据）
-- 新增：景点经纬度字段（支持地图导览与 Haversine 距离计算）
-- ============================================================================

USE `rural_tourism`;

ALTER TABLE `scenic_spot`
  ADD COLUMN `latitude`  DECIMAL(10, 6) DEFAULT 30.259244 COMMENT '纬度（地图导览用）' AFTER `address`,
  ADD COLUMN `longitude` DECIMAL(10, 6) DEFAULT 120.129021 COMMENT '经度（地图导览用）' AFTER `latitude`;

UPDATE `scenic_spot` SET `latitude` = 30.289500, `longitude` = 120.068200 WHERE `id` = 1;
UPDATE `scenic_spot` SET `latitude` = 30.214800, `longitude` = 120.095600 WHERE `id` = 2;
UPDATE `scenic_spot` SET `latitude` = 30.186400, `longitude` = 120.148900 WHERE `id` = 3;
UPDATE `scenic_spot` SET `latitude` = 30.241200, `longitude` = 120.032400 WHERE `id` = 4;
