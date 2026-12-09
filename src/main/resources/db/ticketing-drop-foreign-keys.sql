-- Cue ticket_db：移除物理外键，关联关系改由应用层校验。
-- 本脚本用于已有数据库，一次性执行；已移除约束后不要重复运行。
-- 保留所有关联字段、普通索引、主键、唯一约束及现有数据。
-- 新建数据库请使用 ticketing-schema-v1.sql。
USE `ticket_db`;
SET SESSION lock_wait_timeout = 5;


ALTER TABLE `tb_event`
  DROP FOREIGN KEY `fk_event_category`;

ALTER TABLE `tb_event_follow`
  DROP FOREIGN KEY `fk_event_follow_event`,
  DROP FOREIGN KEY `fk_event_follow_user`;

ALTER TABLE `tb_event_post`
  DROP FOREIGN KEY `fk_event_post_event`,
  DROP FOREIGN KEY `fk_event_post_user`;

ALTER TABLE `tb_event_post_comment`
  DROP FOREIGN KEY `fk_event_post_comment_parent`,
  DROP FOREIGN KEY `fk_event_post_comment_post`,
  DROP FOREIGN KEY `fk_event_post_comment_user`;

ALTER TABLE `tb_event_post_like`
  DROP FOREIGN KEY `fk_event_post_like_post`,
  DROP FOREIGN KEY `fk_event_post_like_user`;

ALTER TABLE `tb_event_post_media`
  DROP FOREIGN KEY `fk_event_post_media_post`;

ALTER TABLE `tb_event_session`
  DROP FOREIGN KEY `fk_session_event`,
  DROP FOREIGN KEY `fk_session_venue`;

ALTER TABLE `tb_follow`
  DROP FOREIGN KEY `fk_follow_target`,
  DROP FOREIGN KEY `fk_follow_user`;

ALTER TABLE `tb_session_buyer_quota`
  DROP FOREIGN KEY `fk_buyer_quota_session`,
  DROP FOREIGN KEY `fk_buyer_quota_user`;

ALTER TABLE `tb_session_holder_claim`
  DROP FOREIGN KEY `fk_holder_claim_session`,
  DROP FOREIGN KEY `fk_holder_claim_ticket`,
  DROP FOREIGN KEY `fk_holder_claim_user`;

ALTER TABLE `tb_ticket`
  DROP FOREIGN KEY `fk_ticket_checkin_user`,
  DROP FOREIGN KEY `fk_ticket_holder`,
  DROP FOREIGN KEY `fk_ticket_order`,
  DROP FOREIGN KEY `fk_ticket_session`;

ALTER TABLE `tb_ticket_order`
  DROP FOREIGN KEY `fk_ticket_order_buyer`,
  DROP FOREIGN KEY `fk_ticket_order_session`;

ALTER TABLE `tb_user_info`
  DROP FOREIGN KEY `fk_user_info_user`;
