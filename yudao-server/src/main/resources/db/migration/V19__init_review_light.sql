-- =====================================================
-- V19: 智能审查（review）轻量记录表
--
-- 背景:
--   * 智慧中心「智能审查」对接 smart-review-poc（Python 侧车，端口 8200）。
--   * Java 只负责登录、租户、文件与记录留存，审查能力仍由 Python 侧车提供。
--   * 为避免在 Java 侧重复拆分 findings/metrics 表，这里用 task_json 保存侧车返回的完整任务，
--     列表/详情直接回显；后续如需多维统计再单独建表。
--   * 使用 CREATE TABLE IF NOT EXISTS，对已有库/全新库均幂等安全。
-- =====================================================

CREATE TABLE IF NOT EXISTS `review_record` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `task_id` varchar(64) DEFAULT NULL COMMENT '侧车任务编号',
  `type` varchar(16) NOT NULL COMMENT '审查类型: bid=招标文件, price=最高投标限价, contract=合同',
  `project` varchar(255) DEFAULT '' COMMENT '项目名称',
  `section_name` varchar(255) DEFAULT '' COMMENT '标段名称',
  `company` varchar(255) DEFAULT '' COMMENT '单位名称',
  `bid_method` varchar(64) DEFAULT '' COMMENT '招标方式',
  `category` varchar(255) DEFAULT '' COMMENT '分类',
  `task_type` varchar(64) DEFAULT '' COMMENT '任务类型',
  `status` varchar(16) NOT NULL DEFAULT 'QUEUED' COMMENT '状态: QUEUED/RUNNING/DONE/FAILED',
  `progress` int NOT NULL DEFAULT '0' COMMENT '进度 0-100',
  `engine` varchar(16) DEFAULT NULL COMMENT '实际执行引擎: RULE/DSH/DIRECT_API',
  `error` varchar(1000) DEFAULT NULL COMMENT '失败原因',
  `file_names` text COMMENT '上传文件名（JSON 数组字符串）',
  `task_json` longtext COMMENT '侧车返回的完整任务 JSON',
  `tenant_id` bigint NOT NULL DEFAULT '0' COMMENT '租户编号',
  `creator` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updater` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否删除',
  PRIMARY KEY (`id`),
  KEY `idx_review_record_task` (`task_id`),
  KEY `idx_review_record_type_status` (`type`, `status`),
  KEY `idx_review_record_tenant` (`tenant_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='智能审查记录';
