-- =====================================================
-- V20: 知识库操作日志
--
-- 背景:
--   * 知识库管理/权限配置页需要展示「操作日志」。
--   * 在入库（上传文档）、删除（知识库/文件）、授权（共享部门、公开状态）等动作处埋点。
--   * 使用 CREATE TABLE IF NOT EXISTS，对已有库/全新库均幂等安全。
-- =====================================================

CREATE TABLE IF NOT EXISTS `kb_operation_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `kb_id` bigint DEFAULT NULL COMMENT '知识库ID',
  `kb_name` varchar(255) DEFAULT '' COMMENT '知识库名称',
  `operation` varchar(32) NOT NULL DEFAULT '' COMMENT '操作类型: create/update/delete/upload/delete_file/rename_file/move_file/share/public',
  `target` varchar(512) DEFAULT '' COMMENT '操作对象（文件名/部门/知识库名等）',
  `user_id` bigint DEFAULT NULL COMMENT '操作人ID',
  `user_name` varchar(128) DEFAULT '' COMMENT '操作人姓名',
  `ip` varchar(64) DEFAULT '' COMMENT '客户端IP',
  `result` tinyint NOT NULL DEFAULT '0' COMMENT '结果: 0=成功, 1=失败',
  `detail` varchar(1000) DEFAULT '' COMMENT '备注/详情',
  `creator` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updater` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint DEFAULT '0' COMMENT '逻辑删除: 0=未删除, 1=已删除',
  `tenant_id` bigint DEFAULT '0' COMMENT '租户ID: 0=默认租户',
  PRIMARY KEY (`id`),
  KEY `idx_kb_time` (`kb_id`, `create_time`),
  KEY `idx_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='知识库操作日志';
