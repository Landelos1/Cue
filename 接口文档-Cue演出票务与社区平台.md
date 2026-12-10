# Cue 演出发现与票务平台接口文档

**版本：** 0.4  
**状态：** 持续实现中；演出关注、Redis 热度榜、社区动态、评论、用户关注和 Redis Feed 已实现。其他历史规划以实际代码为准。  
**适用前端：** Frontend/ticketing-web  
**目标数据库：** ticket_db；旧黑马点评数据仍在 hmdp。

## 1. 通用约定

### 1.1 地址和响应包装

浏览器访问 http://localhost:8082。浏览器请求以 /api 开头；Nginx 去掉 /api 后转发到 Spring Boot 8081。例如，浏览器请求 /api/v1/events，对应 Controller 路径 /v1/events。

成功响应沿用当前 Result：

    {
      "success": true,
      "errorMsg": null,
      "data": {},
      "total": null
    }

失败响应：

    {
      "success": false,
      "errorMsg": "场次库存不足",
      "data": null,
      "total": null
    }

列表接口的 data 直接返回数组，total 为记录总数；单个对象和 token 放在 data 中。建议使用 HTTP 状态码：参数错误 400、未登录 401、无权访问 403、资源不存在 404、业务冲突或库存不足 409、请求过频 429、服务异常 500。

### 1.2 字段、金额、时间和登录态

- JSON 使用 lower camel case 和 UTF-8。
- 金额以整数分传输，字段名以 Cents 结尾；38000 表示 380 元。
- 时间采用 ISO-8601，例如 2027-01-23T19:30:00+08:00。
- 登录接口返回 token 字符串；后续请求在 authorization 请求头携带原始 token，不加 Bearer 前缀，以兼容现有拦截器。
- buyerUserId、社区作者 ID 等身份字段由服务端 token 上下文确定，不能相信客户端传入的当前用户 ID。
- 新项目用户 ID 来自 ticket_db.tb_user；不能使用旧 hmdp.tb_user 的 ID 替代。

### 1.3 实现状态

本文是前后端实现契约，不表示后端已经实现这些接口。当前前端 src/api.js 已按下列路径发起请求；接口缺失时，auto 模式保留演示数据提示并使用本地体验数据。

## 2. 演出与场次接口

**浏览器路径前缀：** /api/v1/events  
**Spring 路径前缀：** /v1/events

### 2.1 演出列表

**请求路径：** GET /api/v1/events  
**作用：** 按城市、分类和关键词筛选演出，并按最近开场时间或热度排序。前端发现页调用。

**传入参数：**

| 位置 | 参数 | 类型 | 必填 | 说明 |
|---|---|---|---|---|
| Query | city | string | 否 | 城市名；全部或省略表示不筛选 |
| Query | category | string | 否 | 分类名；全部或省略表示不筛选 |
| Query | sort | string | 否 | near 按最近开场时间，hot 按热度倒序；默认 near |
| Query | keyword | string | 否 | 搜索标题、副标题、主办方和场馆 |
| Query | limit | integer | 否 | 页大小，默认 20，最大 50；前端当前未传 |
| Query | cursor | string | 否 | 后续游标分页使用；前端当前未传 |

前端当前请求示例：GET /api/v1/events?city=杭州&category=演唱会&sort=near&keyword=冬日

**返回参数：** data 为演出数组，total 为总记录数。

| 字段 | 类型 | 说明 |
|---|---|---|
| id | number/string | 演出 ID |
| title | string | 演出名称 |
| subtitle | string/null | 副标题 |
| description | string/null | 介绍 |
| category | string | 分类名称，不是分类 ID |
| city | string | 最近可展示场次所在城市 |
| venueName | string | 最近可展示场次的场馆名 |
| coverUrl | string/null | 封面地址 |
| status | string | 演出状态，见第 8 节 |
| heatScore | number | 榜单展示热度 |
| startingPriceCents | integer | 后续可售场次最低价，单位分 |
| firstSessionTime | string/null | 最近场次开场时间 |
| followedByMe | boolean | 当前用户是否关注；未登录时为 false |

### 2.2 演出热度榜

**请求路径：** GET /api/v1/events/hot  
**作用：** 返回指定城市和周期的热门演出；发现页热度条和热度榜页调用。

| 位置 | 参数 | 类型 | 必填 | 说明 |
|---|---|---|---|---|
| Query | city | string | 否 | 城市名；全部或省略表示不筛选 |
| Query | period | string | 否 | day 今天、week 最近 7 天、month 最近一个月；默认 week |
| Query | limit | integer | 否 | 返回条数，默认 20，范围 1～50 |
| Header | authorization | string | 否 | 登录 token，用于补充当前用户的 followedByMe |

**返回参数：** data 为演出数组，字段与 2.1 相同；total 为本次返回的条数。按 Redis ZSet 的 score 降序，score 相同时按 Redis 成员顺序返回。

**统计规则：** heatScore 是“关注时间在所选周期内，且目前仍未取消的关注人数”，不包含社区评论或点赞。仅展示已发布可售、分类启用的演出；传城市时要求有该城市的未来可售场次。先按全国分值排序，再筛城市，最后限制条数。

**缓存规则：** Key 为 cue:event:rank:day、week、month，ZSet member 是演出 ID，score 是关注人数。缓存缺失时从 tb_event_follow 聚合生成，60 秒后过期以刷新滚动周期。关注、取关或演出修改/删除提交后清除旧榜单，下一次查询再生成。命中时从 Redis 读取顺序和分数，只去数据库批量获取展示信息，不重复聚合关注数。首期未加入榜单并发重建锁及补偿，交叉重建时允许短暂旧值，由 TTL 刷新。

### 2.3 演出详情

**请求路径：** GET /api/v1/events/{eventId}  
**作用：** 返回演出详情页展示信息。

| 位置 | 参数 | 类型 | 必填 | 说明 |
|---|---|---|---|---|
| Path | eventId | number/string | 是 | 演出 ID |
| Header | authorization | string | 否 | 登录 token，用于填充 followedByMe |

**返回参数：** 返回 2.1 的演出项字段，并包含完整 description 和 organizer。演出不存在时返回 404 EVENT_NOT_FOUND。公共演出缓存不保存当前用户的关注状态；每次从缓存取出详情后再根据登录态补充 followedByMe，防止不同账号串数据。

### 2.4 演出场次列表

**请求路径：** GET /api/v1/events/{eventId}/sessions  
**作用：** 返回演出下的场次，供用户选择日期、场馆和票价。

| 位置 | 参数 | 类型 | 必填 | 说明 |
|---|---|---|---|---|
| Path | eventId | number/string | 是 | 演出 ID |

**返回参数：** data 为按 startTime 升序排列的场次数组。

| 字段 | 类型 | 说明 |
|---|---|---|
| id | number/string | 场次 ID |
| eventId | number/string | 演出 ID |
| venueId | number/string | 场馆 ID |
| venueName | string | 场馆名称 |
| city | string | 城市 |
| startTime | string | 开场时间 |
| saleStartTime | string | 开售时间 |
| saleEndTime | string/null | 停售时间 |
| ticketPriceCents | integer | 单张票价，单位分；一个场次只有一个票价 |
| totalStock | integer | 总票数 |
| availableStock | integer | 当前可售数，仅供展示 |
| purchaseLimit | integer | 当前买家在本场次累计限购数，默认 3 |
| status | string | 场次状态，见第 8 节 |

下单时必须重新检查开售时间、场次状态和库存；不能依赖此接口返回的库存快照。

### 2.5 演出关注

**功能路径前缀：** /api/v1/events/{eventId}/follow；以下接口均要求登录。

#### 2.5.1 关注演出

**请求路径：** PUT /api/v1/events/{eventId}/follow  
**作用：** 保存当前用户与演出的关注关系，供个人中心和热度榜使用。

| 位置 | 参数 | 类型 | 必填 | 说明 |
|---|---|---|---|---|
| Path | eventId | long | 是 | 演出 ID；不存在或草稿演出返回 404 |
| Header | authorization | string | 是 | 当前登录 token；不能由请求体指定 userId |

**返回参数：** Result.ok()，data 为 null。不需要请求体。重复 PUT 不会重复插入关注关系或增加热度。事务提交后删除演出详情缓存和日/周/月榜单缓存，查询时再生成。

#### 2.5.2 取消关注演出

**请求路径：** DELETE /api/v1/events/{eventId}/follow  
**作用：** 删除当前用户与演出的关注关系；同步影响个人中心关注数、关注列表及热度榜。

**传入参数：** Path eventId、Header authorization；类型和规则同 2.5.1，不需要请求体。  
**返回参数：** Result.ok()，data 为 null。重复 DELETE 仍返回成功，不重复扣减热度。演出不存在或为草稿时返回 404。

#### 2.5.3 查询关注状态

**请求路径：** GET /api/v1/events/{eventId}/follow  
**作用：** 单独查询当前账号是否关注演出；用于登录或切换账号后刷新按钮状态。

**传入参数：** Path eventId、Header authorization；类型和规则同 2.5.1。  
**返回参数：** data 为 boolean，true 已关注，false 未关注。演出列表、详情和热度榜也会返回 followedByMe；匿名浏览这些公开接口时该字段为 false。

### 2.6 演出列表响应示例

    {
      "success": true,
      "errorMsg": null,
      "data": [{
        "id": 1,
        "title": "未来声场·冬日现场",
        "subtitle": "独立数据库联调演示活动",
        "category": "演唱会",
        "city": "杭州",
        "venueName": "杭州演出中心（演示）",
        "coverUrl": null,
        "status": "ON_SALE",
        "heatScore": 0,
        "startingPriceCents": 38000,
        "firstSessionTime": "2027-01-23T19:30:00+08:00",
        "followedByMe": false
      }],
      "total": 7
    }

## 3. 用户账号接口

**浏览器路径前缀：** /api/user  
**Spring 路径前缀：** /user

### 3.1 发送验证码

**请求路径：** POST /api/user/code?phone=13800000000  
**作用：** 为手机号发送登录/注册验证码；验证码限时保存在 Redis。

**传入参数：** Query phone，string，必填，11 位手机号。  
**返回参数：** Result.ok()，data 为空。生产环境不应返回验证码。

### 3.2 手机号登录/注册

**请求路径：** POST /api/user/login  
**作用：** 校验验证码；首次验证成功后在 ticket_db.tb_user 创建账号并返回 token。

**传入参数：** JSON Body。

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| phone | string | 是 | 手机号 |
| code | string | 是 | 服务端验证码 |

请求示例：

    {"phone":"13800000000","code":"服务端验证码"}

**返回参数：** data 为 token 字符串。前端随后请求 GET /api/user/me，并在 authorization 请求头中发送 token。

### 3.3 获取当前用户

**请求路径：** GET /api/user/me  
**作用：** 获取登录用户，供个人中心、下单人身份和导航使用。  
**传入参数：** Header authorization，必填。  
**返回参数：** data 对象至少含 id、phone、nickName、icon；id 来自 ticket_db.tb_user。

### 3.4 登出

**请求路径：** POST /api/user/logout  
**作用：** 使当前 token 失效。  
**传入参数：** Header authorization，必填。  
**返回参数：** Result.ok()；重复登出幂等。

当前旧 Controller 的 logout 尚未完成；切换新库登录时需实现 token 失效，不能只在前端删除 token。

## 4. 订单与门票接口

**浏览器路径前缀：** /api/v1/orders  
**Spring 路径前缀：** /v1/orders

购票规则：一个场次一份库存和一个票价；买家身份从登录态取得；买家同场次待支付与已支付合计最多 3 张，还需遵守场次 purchaseLimit，允许多笔订单；每张票绑定已注册持票人，同持票人同场次最多占用一张票，待支付也算占用。取消待支付订单后释放额度和持票资格。

### 4.1 创建待支付订单

**请求路径：** POST /api/v1/orders  
**作用：** 校验购票资格，原子预占库存、买家额度及持票人资格，提交本地异步任务后立即返回订单号。后台线程创建待支付订单，相同请求重试返回原订单号。  
**传入参数：**

Header：

| 参数 | 类型 | 必填 | 说明 |
|---|---|---|---|
| authorization | string | 是 | 登录 token |
| Idempotency-Key | string | 是 | 一次购买的请求标识，1～64 位字母、数字、下划线或横线，推荐 UUID；网络重试必须复用 |

JSON Body：

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| sessionId | number/string | 是 | 场次 ID |
| holderUserIds | number[]/string[] | 是 | 1 至 3 个已注册持票人 ID；不可重复；建议使用数字字符串避免前端大整数精度丢失 |

请求示例：

    {"sessionId":1,"holderUserIds":[1001,1002]}

客户端不传 buyerUserId、quantity、票档 ID 或库存。买家 ID 从 token 取得，数量由持票人列表长度推导。

**返回参数：** `Result.data` 为已受理请求的订单号字符串，不代表订单已落库。通过原有 `GET /api/v1/orders/{orderNo}` 查询详情；暂未查到时可稍后手动重新查询。

幂等规则：同买家、同 Key、同场次与持票人返回原订单号，持票人换序仍算相同内容；同 Key 换内容返回 409；首个请求仍在排队时从 Redis 返回原订单号，不重复投递。已支付、已取消订单的相同请求也返回原订单号，要重新购买需生成新 Key。缺少请求头返回 400。队列满或关闭时拒绝新任务并尝试释放预占，使用原 Key 重试。

后台数据库事务明确回滚时触发 Redis 预占释放；创建成功后保留资源占用，不另设确认步骤。取消订单提交后通过事务回调释放 Redis 资源。本地内存队列在强制退出时可能丢任务；自动恢复、自动补偿和 Kafka 尚未实现。代码阅读与初始化方式见 [异步购票链路说明](Backend/cue-backend/docs/异步购票链路说明.md)。

### 4.2 订单列表

**请求路径：** GET /api/v1/orders?limit=50&cursor=...  
**作用：** 返回当前用户作为买家或持票人的订单，为个人票夹提供数据。

| 位置 | 参数 | 类型 | 必填 | 说明 |
|---|---|---|---|---|
| Header | authorization | string | 是 | 登录 token |
| Query | limit | integer | 否 | 默认 50，最大 50；前端当前传 50 |
| Query | cursor | string | 否 | 下一页游标；前端当前未传 |

**返回参数：** data 为订单数组。每项含 orderNo、buyerUserId、eventTitle、sessionStartTime、venueName、quantity、totalAmountCents、status、createdAt、tickets。当前用户只是持票人时，仅返回其关联票项。

### 4.3 订单详情

**请求路径：** GET /api/v1/orders/{orderNo}  
**作用：** 按订单号查询订单详情，订单创建成功后前端跳转到此接口对应的页面读取详情。  
**传入参数：** Path orderNo 必填；Header authorization 必填。  
**返回参数：** 单个订单对象，字段包括 4.2 中的订单字段及支付截止时间、场馆信息等。仅买家或该订单持票人可查看；持票人只可见自己的票项。

### 4.4 模拟支付

**请求路径：** POST /api/v1/orders/{orderNo}/mock-payment  
**作用：** 开发阶段模拟支付并更新订单、门票状态。  
**传入参数：** Path orderNo 必填；Header authorization 必填；无 Body。  
**返回参数：** 更新后的订单详情。只有买家能支付 PENDING_PAYMENT；重复支付幂等。支付后额度从待支付转为已支付，累计限购数量不减少。当前没有自动超时关单。

### 4.5 取消订单

**请求路径：** POST /api/v1/orders/{orderNo}/cancel  
**作用：** 取消待支付订单并释放库存、买家额度和持票人占用。  
**传入参数：** Path orderNo 必填；Header authorization 必填；无 Body。  
**返回参数：** 更新后的订单详情。仅买家可取消 PENDING_PAYMENT；数据库提交后释放 Redis 资源，重复取消不会重复增加库存。

### 4.6 订单和门票状态

订单状态：PENDING_PAYMENT、PAID、CANCELLED、EXPIRED、PARTIALLY_CHECKED_IN、CHECKED_IN、REFUNDED。  
门票状态：PENDING_PAYMENT、VALID、CHECKED_IN、CANCELLED、REFUNDED。数据库可使用 tinyint；API 返回字符串。

## 5. 社区接口

**浏览器路径前缀：** /api/v1/community  
**Spring 路径前缀：** /v1/community

### 5.1 热门动态和关注 Feed（已实现，使用两个独立接口）

**请求路径：** GET /api/v1/community/posts/hot?current=1&limit=10  
**作用：** 公开查询热门动态，按点赞数、动态 ID 倒序分页。

| 位置 | 参数 | 类型 | 必填 | 说明 |
|---|---|---|---|---|
| Header | authorization | string | 否 | 登录后附带本人点赞、关注状态 |
| Query | current | integer | 否 | 页码，从 1 开始，默认 1 |
| Query | limit | integer | 否 | 默认 10，范围 1～50 |

**返回参数：** `data` 为动态数组，`total` 为总条数。动态字段：id、userId、nickname、icon、eventId、eventTitle、content、createdAt、updatedAt、status、likeCount、commentCount、likedByMe、followedByMe。不返回作者手机号或密码；评论通过独立评论接口读取。

**请求路径：** GET /api/v1/community/feed?max=...&offset=0&limit=10  
**作用：** 登录后读取自己的 Redis Feed 收件箱，按发布时间倒序滚动分页。

| 位置 | 参数 | 类型 | 必填 | 说明 |
|---|---|---|---|---|
| Header | authorization | string | 是 | 只能读自己的收件箱 |
| Query | max | long | 否 | 最大时间戳，单位毫秒；第一页不传，后续传上一页的 minTime |
| Query | offset | integer | 否 | 与 max 同时间的记录已经读过多少条，默认 0；后续传上一页的 offset |
| Query | limit | integer | 否 | 默认 10，范围 1～50 |

**返回参数：** `data` 为 `{list, minTime, offset, hasMore}`；list 中动态字段与热门动态相同。minTime 为本页读到的最小时间戳，offset 为该时间下累计已读记录数。hasMore=true 时可继续加载。

示例：`{"success":true,"data":{"list":[],"minTime":1796832000000,"offset":2,"hasMore":true}}`。列表可能因删除或取关被过滤为空，但游标仍前进；不能仅凭 list 为空认定已经到底，应看 hasMore。

规则与 HMDP 一致：关注后发布的新动态才推送到粉丝收件箱，不补推历史动态。取关作者或删除动态后，读取时过滤原有 ID。收件箱依赖 Redis 数据持久化，本版不实现 Redis 清库后的历史 Feed 自动重建。

### 5.2 发布动态

**请求路径：** POST /api/v1/community/posts  
**作用：** 发布文字动态，可选关联一个演出。  
**传入参数：** Header authorization 必填；JSON Body：

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| content | string | 是 | 去除首尾空白后不可为空 |
| eventId | number/string/null | 否 | 关联演出 ID |

请求示例：{"content":"期待这场现场","eventId":1}

**返回参数：** `data` 为新动态 ID。正文最多 2000 字，去除首尾空白后保存；作者 ID 从 token 取得，likeCount 和 commentCount 初始为 0。客户端提交的 id、userId、计数和状态不会用于保存。动态提交成功后才向粉丝推送 ID；详情通过 GET /posts/{postId} 获取。

### 5.3 动态详情和删除

| 请求路径 | 作用 | 传入参数 | 返回参数 |
|---|---|---|---|
| GET /api/v1/community/posts/{postId} | 读取动态详情 | Path postId；authorization 可选 | 单个动态，字段同热门列表，不包含评论列表 |
| DELETE /api/v1/community/posts/{postId} | 作者删除自己的动态 | Path postId；authorization 必填 | Result.ok()；首期软删除 |

### 5.4 点赞/取消点赞

- PUT /api/v1/community/posts/{postId}/like：登录后点赞。
- DELETE /api/v1/community/posts/{postId}/like：登录后取消点赞。

Path postId 和 Header authorization 必填。返回 `Result.ok()`；重复操作幂等，重复 PUT 不多加赞，重复 DELETE 不多减赞。数据库主键 tb_event_post_like(post_id,user_id) 防止重复关系，点赞关系和数量在同一事务内更新；提交后同步 Redis ZSet。

### 5.5 评论

| 请求路径 | 作用 | 传入参数 | 返回参数 |
|---|---|---|---|
| GET /api/v1/community/posts/{postId}/comments | 公开查询最新评论 | Path postId；Query current 默认 1，limit 默认 10、最大 50 | data 为评论数组，total 为评论总数 |
| POST /api/v1/community/posts/{postId}/comments | 登录后发表评论或回复 | Path postId；authorization；Body content 必填、最多 600 字，parentId 可选 | data 为新评论 ID |
| DELETE /api/v1/community/posts/{postId}/comments/{commentId} | 作者删除自己的评论 | Path postId、commentId；authorization | Result.ok()；软删除，重复删除不重复减计数 |

评论字段：id、postId、userId、nickname、icon、parentId、content、status、createdAt、updatedAt。一级评论 parentId 为空；回复时验证父评论属于同一动态且可见。评论写入和动态评论数量在同一事务内维护；删除某条评论不会连带删除其他人的回复。

## 6. 用户关系与个人中心接口

### 6.1 用户关注

**浏览器路径前缀：** /api/v1/follows  
**Spring 路径前缀：** /v1/follows

| 请求路径 | 作用 | 传入参数 | 返回参数 |
|---|---|---|---|
| PUT /api/v1/follows/{userId} | 关注用户 | Path userId；authorization 必填 | Result.ok()；重复请求不新增关系 |
| DELETE /api/v1/follows/{userId} | 取消关注 | Path userId；authorization 必填 | Result.ok()；重复请求不报错 |
| GET /api/v1/follows/{userId}/status | 查询是否关注 | Path userId；authorization 必填 | data 为 boolean |

关注者 ID 从 token 取得；禁止自关注。数据库唯一约束防止重复关系。

### 6.2 个人中心

**浏览器路径前缀：** /api/v1/users/me  
**Spring 路径前缀：** /v1/users/me

| 请求路径 | 作用 | 传入参数 | 返回参数 |
|---|---|---|---|
| GET /api/v1/users/me/summary | 个人中心统计 | authorization 必填 | user、orderCount、followedEventCount、postCount |
| GET /api/v1/users/me/followed-events?limit=12 | 关注演出列表 | authorization 必填；limit 可选 | 演出列表数组 |
| PUT /api/v1/users/me/profile | 修改本人昵称 | authorization 必填；Body {"nickname":"阿开"} | 更新后的用户对象 |

summary.user 至少含 id、phone、nickName、icon。只能修改 token 对应的用户。

## 7. 运营和验票接口（后续）

**浏览器路径前缀：** /api/v1/admin  
**Spring 路径前缀：** /v1/admin  
这些接口不是当前前端必须项，普通购票链路完成后再实现。

| 请求路径 | 作用 | 传入参数 | 返回参数 |
|---|---|---|---|
| POST /api/v1/admin/check-ins | 核验单张门票 | 管理员 token；Body {"ticketCode":"随机票码"} | 核验结果和门票状态 |
| POST /api/v1/admin/events | 新建演出 | 管理员 token；演出字段 | 新演出对象 |
| POST /api/v1/admin/sessions | 新建场次 | 管理员 token；场次字段 | 新场次对象 |

管理员权限必须服务端校验，不能只隐藏前端按钮。

## 8. 状态码、业务错误和并发约束

### 8.1 状态映射

| 数据 | 数据库值 | API 值 |
|---|---:|---|
| 演出/场次 | 0 / 1 / 2 / 3 / 4 | DRAFT / ON_SALE / CLOSED / FINISHED / CANCELLED |
| 订单 | 0 / 1 / 2 / 3 / 4 | PENDING_PAYMENT / PAID / CANCELLED / EXPIRED / REFUNDED |
| 门票 | 0 / 1 / 2 / 3 / 4 | PENDING_PAYMENT / VALID / CHECKED_IN / CANCELLED / REFUNDED |

### 8.2 常见错误

| HTTP | 错误码 | 含义 |
|---:|---|---|
| 400 | INVALID_REQUEST | 参数格式错误，持票人列表为空或含重复 ID |
| 401 | UNAUTHORIZED | 未登录或 token 无效 |
| 403 | FORBIDDEN | 无权查看或操作资源 |
| 404 | EVENT_NOT_FOUND / SESSION_NOT_FOUND | 演出或场次不存在 |
| 409 | SALE_NOT_OPEN | 尚未开售或已停售 |
| 409 | TICKET_STOCK_INSUFFICIENT | 库存不足 |
| 409 | BUYER_LIMIT_EXCEEDED | 买家累计数量超限 |
| 409 | HOLDER_ALREADY_HAS_TICKET | 持票人已有同场次有效票 |
| 409 | IDEMPOTENCY_CONFLICT | 相同幂等键对应不同请求 |
| 429 | TOO_MANY_REQUESTS | 触发限流 |

### 8.3 并发必须保持的不变量

1. MySQL 条件扣减库存仅在 available_stock 大于等于本次数量时成功。
2. 同买家同场次 reserved_quantity + active_quantity 不超过 purchaseLimit。
3. tb_session_holder_claim(session_id,holder_user_id) 联合主键阻止持票人重复占用。
4. Idempotency-Key 防止网络重试重复建单。
5. Redis/Kafka 和 MySQL 不自动构成分布式事务；异步链路必须设计重复消费幂等、失败重试、补偿及对账。

## 9. 当前实现顺序和数据状态

1. 本文按 Vue 前端实际调用和已确认的数据模型整理。
2. 本地 ticket_db 已创建 16 张表；种子脚本 Backend/hm-dianping/src/main/resources/db/ticketing-seed-v1.sql 已执行，并重复运行验证幂等。目前有 5 个分类、7 个场馆、7 场演出和 10 个场次。
3. 当前后端已重写到 Backend/cue-backend，使用独立 ticket_db 数据源，已实现演出查询、登录态和本地队列异步购票；其他模块的规划不代表均已实现。
4. 已加入 Redis Lua 库存/限购/持票资格预占、请求幂等、后台事务落单、MySQL 约束及事务回调释放；临时集成测试验证后删除，只保留缓存与库存预热测试。
5. 本阶段停在 Kafka 接入前；持久化消息、可靠投递、自动补偿和对账留待后续实现。详细边界见异步购票链路说明。
