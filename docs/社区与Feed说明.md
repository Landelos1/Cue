# 社区代码阅读顺序

沿用 HMDP 的推模式 Feed。使用现有 `tb_event_post`、`tb_event_post_comment`、`tb_event_post_like`、`tb_follow`，无需新增表或依赖。

## 1. 先看接口，按功能分别调用

| Controller | 作用 |
|---|---|
| `CommunityPostController` | 热门列表、动态详情、发布、删除、点赞、取消点赞 |
| `PostCommentController` | 查询评论、发表评论、删除评论 |
| `FollowController` | 关注、取关、查询关注状态 |
| `FeedController` | 查询登录用户的关注动态流 |

热门推荐用普通页码分页，关注 Feed 使用滚动分页，不用一个 `tab` 参数混合两套查询。创建操作只返回 ID，评论也通过独立接口查询。完整参数见项目根目录的接口文档。

## 2. 再看发布与 Feed

```text
EventPostServiceImpl.publish
    → 从 UserHolder 获取作者，保存动态
    → 数据库提交成功
    → pushToFollowers 查询粉丝
    → ZADD cue:community:feed:粉丝ID 时间戳 动态ID

FeedService.queryFeed
    → ZREVRANGEBYSCORE 读取当前用户的收件箱
    → 计算 minTime 和 offset
    → 按 ID 联表查动态和公开作者资料
    → 过滤已删除动态、已取关作者，按 Redis 原顺序返回
```

与 HMDP 一样，只推送关注后发布的新动态，不回填历史。收件箱存 ID，正文以数据库为准，删除动态不需要扫描所有粉丝收件箱。

`max` 是读取上限时间，第一页不传。下一页把上一页的 `minTime` 作为 `max`，并带回 `offset`。同一毫秒的数据跨多页时，offset 需要累加；否则会重复读到前面的动态。游标按读取过的收件箱记录计算，即使正文因删除或取关被过滤，也不能停留在旧游标。

## 3. 最后看互动

- 点赞：先锁动态，再检查数据库点赞关系；关系与计数一起更新，提交后同步 Redis ZSet，score 为点赞时间。PUT 和 DELETE 各自幂等，不采用自动取反。
- 关注：保存数据库关系，提交后同步 Redis Set。禁止关注自己；前端不能指定“当前关注者”。
- 评论：先锁动态，再保存评论、修改评论数；删除只允许本人操作，重复删除不重复减计数。
- 删除动态：动态采用软删除，同时删除 `tb_event_post_media` 中的图片地址记录；OSS 文件按当前策略保留。
- `EventPost` 和 `EventPostComment` 已能承载请求和展示字段，额外字段用 `@TableField(exist=false)`，没有再为每个接口创建 DTO。`ScrollResult` 专门承载实体没有的分页游标。

## 4. 当前边界

第一版支持文字和图片动态、可选关联演出、评论与回复、点赞、用户关注、Feed。图片先通过统一上传接口写入 OSS，发布动态时只保存图片 URL。

图片发布链路：

```text
POST /upload/image
    → 上传图片到 OSS，返回图片 URL
POST /v1/community/posts
    → 提交 content 和 mediaUrls
    → tb_event_post 保存正文，tb_event_post_media 保存图片顺序和 URL
GET /v1/community/posts/hot 或 GET /v1/community/posts/{postId}
    → 批量查询图片并回填 mediaUrls
```

Feed 和互动缓存依赖 Redis。数据库与 Redis 使用提交后同步，未加入自动补偿或历史 Feed 重建；Redis 出错时检查日志。测试使用的临时账号、动态和 Redis Key 会清理，临时测试类验证后删除。
