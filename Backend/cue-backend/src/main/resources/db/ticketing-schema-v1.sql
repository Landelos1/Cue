-- Cue 演出票务与社区建表脚本；仅使用逻辑外键。
-- 关联 ID 字段保留，由 Service 校验关联数据并通过事务维护。
-- 主键、唯一约束和查询索引保留；不删除或覆盖已有数据。
-- CREATE TABLE IF NOT EXISTS 不会修改已有表；已有物理外键请使用迁移脚本移除。
CREATE DATABASE IF NOT EXISTS `ticket_db` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE `ticket_db`;


-- 逻辑关联：category_id -> tb_event_category.id
CREATE TABLE IF NOT EXISTS `tb_event` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '演出主键',
  `category_id` bigint unsigned NOT NULL COMMENT '演出分类',
  `title` varchar(160) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '演出名称',
  `subtitle` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '副标题/艺人信息',
  `description` text COLLATE utf8mb4_unicode_ci COMMENT '演出介绍',
  `cover_url` varchar(512) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '封面图地址',
  `organizer` varchar(120) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '主办方',
  `status` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '0草稿，1已发布，2停售，3结束，4取消',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_event_category_status_created` (`category_id`,`status`,`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='演出';

CREATE TABLE IF NOT EXISTS `tb_event_category` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '分类主键',
  `name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '分类名称',
  `icon_url` varchar(512) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '分类图标',
  `sort_order` int unsigned NOT NULL DEFAULT '0' COMMENT '展示顺序',
  `status` tinyint unsigned NOT NULL DEFAULT '1' COMMENT '0停用，1启用',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_event_category_name` (`name`),
  KEY `idx_event_category_status_sort` (`status`,`sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='演出分类';

-- 逻辑关联：event_id -> tb_event.id
-- 逻辑关联：user_id -> tb_user.id
CREATE TABLE IF NOT EXISTS `tb_event_follow` (
  `user_id` bigint unsigned NOT NULL COMMENT '关注者',
  `event_id` bigint unsigned NOT NULL COMMENT '被关注演出',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`user_id`,`event_id`),
  KEY `idx_event_follow_event` (`event_id`,`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户关注演出';

-- 逻辑关联：event_id -> tb_event.id
-- 逻辑关联：user_id -> tb_user.id
CREATE TABLE IF NOT EXISTS `tb_event_post` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '动态主键',
  `user_id` bigint unsigned NOT NULL COMMENT '作者',
  `event_id` bigint unsigned DEFAULT NULL COMMENT '可选关联演出',
  `content` varchar(2000) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '动态正文',
  `like_count` int unsigned NOT NULL DEFAULT '0' COMMENT '点赞数缓存',
  `comment_count` int unsigned NOT NULL DEFAULT '0' COMMENT '评论数缓存',
  `status` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '0正常，1隐藏，2删除',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_event_post_user_created` (`user_id`,`created_at`,`id`),
  KEY `idx_event_post_event_created` (`event_id`,`created_at`,`id`),
  KEY `idx_event_post_status_created` (`status`,`created_at`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='演出社区动态';

-- 逻辑关联：parent_id -> tb_event_post_comment.id
-- 逻辑关联：post_id -> tb_event_post.id
-- 逻辑关联：user_id -> tb_user.id
CREATE TABLE IF NOT EXISTS `tb_event_post_comment` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '评论主键',
  `post_id` bigint unsigned NOT NULL COMMENT '动态',
  `user_id` bigint unsigned NOT NULL COMMENT '评论用户',
  `parent_id` bigint unsigned DEFAULT NULL COMMENT '被回复的评论；一级评论为空',
  `content` varchar(600) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '评论内容',
  `status` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '0正常，1隐藏，2删除',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_event_post_comment_page` (`post_id`,`status`,`created_at`,`id`),
  KEY `idx_event_post_comment_user` (`user_id`,`created_at`),
  KEY `idx_event_post_comment_parent` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='动态评论';

-- 逻辑关联：post_id -> tb_event_post.id
-- 逻辑关联：user_id -> tb_user.id
CREATE TABLE IF NOT EXISTS `tb_event_post_like` (
  `post_id` bigint unsigned NOT NULL COMMENT '动态',
  `user_id` bigint unsigned NOT NULL COMMENT '点赞用户',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`post_id`,`user_id`),
  KEY `idx_event_post_like_user` (`user_id`,`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='动态点赞关系';

-- 逻辑关联：post_id -> tb_event_post.id
CREATE TABLE IF NOT EXISTS `tb_event_post_media` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '媒体主键',
  `post_id` bigint unsigned NOT NULL COMMENT '所属动态',
  `media_url` varchar(512) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '图片/媒体地址',
  `sort_order` smallint unsigned NOT NULL DEFAULT '0' COMMENT '展示顺序',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_event_post_media_sort` (`post_id`,`sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='动态媒体';

-- 逻辑关联：event_id -> tb_event.id
-- 逻辑关联：venue_id -> tb_venue.id
CREATE TABLE IF NOT EXISTS `tb_event_session` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '场次主键',
  `event_id` bigint unsigned NOT NULL COMMENT '所属演出',
  `venue_id` bigint unsigned NOT NULL COMMENT '举办场馆',
  `start_time` datetime NOT NULL COMMENT '演出开始时间',
  `sale_start_time` datetime NOT NULL COMMENT '开售时间',
  `sale_end_time` datetime DEFAULT NULL COMMENT '停售时间',
  `ticket_price` bigint unsigned NOT NULL COMMENT '单张票价，单位分；首期每场次单一票价',
  `total_stock` int unsigned NOT NULL COMMENT '场次总票数',
  `available_stock` int unsigned NOT NULL COMMENT '数据库当前可售数；创建时等于total_stock',
  `purchase_limit` tinyint unsigned NOT NULL DEFAULT '3' COMMENT '每个买家在本场次累计限购数',
  `status` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '0草稿，1可售，2停售，3结束，4取消；售罄由库存判断',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_session_event_start` (`event_id`,`start_time`),
  KEY `idx_session_venue_start` (`venue_id`,`start_time`),
  KEY `idx_session_sale_status_time` (`status`,`sale_start_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='演出场次与库存';

-- 逻辑关联：follow_user_id -> tb_user.id
-- 逻辑关联：user_id -> tb_user.id
CREATE TABLE IF NOT EXISTS `tb_follow` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '关注关系主键',
  `user_id` bigint unsigned NOT NULL COMMENT '关注者用户ID',
  `follow_user_id` bigint unsigned NOT NULL COMMENT '被关注者用户ID',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_follow_pair` (`user_id`,`follow_user_id`),
  KEY `idx_followee_user` (`follow_user_id`,`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户关注关系';

-- 逻辑关联：session_id -> tb_event_session.id
-- 逻辑关联：buyer_user_id -> tb_user.id
CREATE TABLE IF NOT EXISTS `tb_session_buyer_quota` (
  `session_id` bigint unsigned NOT NULL COMMENT '演出场次',
  `buyer_user_id` bigint unsigned NOT NULL COMMENT '下单买家',
  `reserved_quantity` smallint unsigned NOT NULL DEFAULT '0' COMMENT '待支付订单预占数量',
  `active_quantity` smallint unsigned NOT NULL DEFAULT '0' COMMENT '已支付有效数量',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`session_id`,`buyer_user_id`),
  KEY `fk_buyer_quota_user` (`buyer_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='买家场次限购计数';

-- 逻辑关联：session_id -> tb_event_session.id
-- 逻辑关联：ticket_id -> tb_ticket.id
-- 逻辑关联：holder_user_id -> tb_user.id
CREATE TABLE IF NOT EXISTS `tb_session_holder_claim` (
  `session_id` bigint unsigned NOT NULL COMMENT '演出场次',
  `holder_user_id` bigint unsigned NOT NULL COMMENT '当前持票用户',
  `ticket_id` bigint unsigned NOT NULL COMMENT '占用该资格的门票',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`session_id`,`holder_user_id`),
  UNIQUE KEY `uk_holder_claim_ticket` (`ticket_id`),
  KEY `fk_holder_claim_user` (`holder_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='有效持票人占用；取消/超时后释放此行';

-- 逻辑关联：checked_in_by -> tb_user.id
-- 逻辑关联：holder_user_id -> tb_user.id
-- 逻辑关联：order_id -> tb_ticket_order.id
-- 逻辑关联：session_id -> tb_event_session.id
CREATE TABLE IF NOT EXISTS `tb_ticket` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '单张门票主键',
  `ticket_code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '随机唯一核验码',
  `order_id` bigint unsigned NOT NULL COMMENT '所属订单',
  `session_id` bigint unsigned NOT NULL COMMENT '演出场次',
  `holder_user_id` bigint unsigned NOT NULL COMMENT '持票人用户',
  `status` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '0待支付，1有效，2已核验，3已取消，4已退款',
  `checked_in_at` datetime DEFAULT NULL COMMENT '核验时间',
  `checked_in_by` bigint unsigned DEFAULT NULL COMMENT '核验操作员用户ID',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_ticket_code` (`ticket_code`),
  UNIQUE KEY `uk_ticket_order_holder` (`order_id`,`holder_user_id`),
  KEY `idx_ticket_holder_session_status` (`holder_user_id`,`session_id`,`status`),
  KEY `fk_ticket_session` (`session_id`),
  KEY `fk_ticket_checkin_user` (`checked_in_by`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='单张演出门票';

-- 逻辑关联：buyer_user_id -> tb_user.id
-- 逻辑关联：session_id -> tb_event_session.id
CREATE TABLE IF NOT EXISTS `tb_ticket_order` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '订单主键',
  `order_no` varchar(40) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '业务订单号',
  `buyer_user_id` bigint unsigned NOT NULL COMMENT '下单人，取自登录态',
  `session_id` bigint unsigned NOT NULL COMMENT '演出场次',
  `quantity` tinyint unsigned NOT NULL COMMENT '票数，1至场次限购数',
  `unit_price` bigint unsigned NOT NULL COMMENT '下单时单价快照，单位分',
  `total_amount` bigint unsigned NOT NULL COMMENT '订单金额快照，单位分',
  `status` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '0待支付，1已支付，2已取消，3已超时，4已退款',
  `idempotency_key` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '客户端下单幂等键',
  `request_hash` char(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '规范化请求摘要',
  `pay_deadline` datetime DEFAULT NULL COMMENT '支付截止时间',
  `paid_at` datetime DEFAULT NULL COMMENT '支付时间',
  `closed_at` datetime DEFAULT NULL COMMENT '取消/超时时间',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_ticket_order_no` (`order_no`),
  UNIQUE KEY `uk_ticket_order_idempotency` (`buyer_user_id`,`idempotency_key`),
  KEY `idx_ticket_order_buyer_created` (`buyer_user_id`,`created_at`),
  KEY `idx_ticket_order_status_deadline` (`status`,`pay_deadline`),
  KEY `idx_ticket_order_session_status` (`session_id`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='演出票务订单';

CREATE TABLE IF NOT EXISTS `tb_user` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '用户主键',
  `phone` varchar(11) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '手机号',
  `password` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT '' COMMENT '加密密码；验证码登录可为空',
  `nick_name` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT '' COMMENT '用户昵称',
  `icon` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT '' COMMENT '头像地址',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_phone` (`phone`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='项目用户账号';

-- 逻辑关联：user_id -> tb_user.id
CREATE TABLE IF NOT EXISTS `tb_user_info` (
  `user_id` bigint unsigned NOT NULL COMMENT '用户ID',
  `city` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT '' COMMENT '常驻城市',
  `introduce` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '个人介绍',
  `fans` int unsigned NOT NULL DEFAULT '0' COMMENT '粉丝数缓存',
  `followee` int unsigned NOT NULL DEFAULT '0' COMMENT '关注数缓存',
  `gender` tinyint unsigned DEFAULT NULL COMMENT '性别；NULL未知，0男，1女',
  `birthday` date DEFAULT NULL COMMENT '生日',
  `credits` int unsigned NOT NULL DEFAULT '0' COMMENT '积分',
  `level` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '会员级别',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='项目用户资料';

CREATE TABLE IF NOT EXISTS `tb_venue` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '场馆主键',
  `name` varchar(120) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '场馆名称',
  `city` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '城市',
  `address` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '详细地址',
  `longitude` decimal(10,7) DEFAULT NULL COMMENT '经度',
  `latitude` decimal(10,7) DEFAULT NULL COMMENT '纬度',
  `status` tinyint unsigned NOT NULL DEFAULT '1' COMMENT '0停用，1启用',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_venue_city_status` (`city`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='演出场馆';
