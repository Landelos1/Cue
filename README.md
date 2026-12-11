# Cue

### 演出发现、限量购票与现场社区

Cue 是一个前后端分离的演出票务项目。用户可以发现演出、选择场次、为自己或已注册的朋友购票，也可以在社区分享现场、关注用户并浏览关注动态。

项目围绕一条完整的购票链路展开，将 Redis 缓存、Lua 原子预占、请求幂等、Kafka 异步下单和数据库事务放到具体业务中实现。

[快速开始](#快速开始) · [购票链路](#购票链路) · [Redis 设计](#redis-设计) · [压测结果](#压力测试) · [接口概览](#接口概览) · [代码导读](#代码导读)

## 功能概览

| 模块 | 已实现能力 |
| --- | --- |
| 演出发现 | 城市、分类和关键词筛选，演出详情，场次查询，演出关注 |
| 门票抢购 | 场次库存预热，Lua 原子校验与预占，累计限购，持票人资格校验 |
| 订单 | 幂等请求，Kafka 异步创建，订单列表与详情，模拟支付，主动取消，超时关闭 |
| 现场社区 | 图文动态，评论与回复，点赞，关注用户，推模式 Feed 滚动分页 |
| 热度榜 | 根据演出关注数生成日、周、月周期榜单，Redis ZSet 排序 |
| 用户中心 | 手机号验证码登录，个人资料，头像上传，关注演出与个人统计 |
| 文件上传 | 统一上传接口，JPG / PNG 内容识别，阿里云 OSS 存储，图片 URL 回显 |
| 页面交互 | 异步订单查询重试，支付与取消操作状态，错误提示，真实接口与本地体验模式 |

短信验证码通过开发日志查看。支付采用点击确认的模拟流程。当前每个场次采用单一票价，购票单位为张。

## 技术栈

| 层次 | 技术 |
| --- | --- |
| 后端 | Java 17、Spring Boot 3.5.16、Spring MVC、Bean Validation |
| 数据访问 | MyBatis-Plus 3.5.19、MySQL、数据库事务与条件更新 |
| Redis | Spring Data Redis、String / Hash / Set / ZSet、Lua |
| 消息队列 | Spring Kafka、生产者幂等、按记录提交消费位点 |
| 对象存储 | 阿里云 OSS SDK 3.17.4 |
| 前端 | Vue 3.5、Vue Router 4、Pinia 3、Vite 8 |
| 接入层 | Nginx 静态资源服务、反向代理、双实例轮询与被动健康检查 |
| 工具 | Maven、npm、Hutool、Lombok |

## 系统结构

```mermaid
flowchart LR
    Browser[浏览器 · Vue 3] --> Nginx[Nginx · 8082]
    Nginx --> API1[Spring Boot · 8081]
    Nginx --> API2[Spring Boot · 8083]
    API1 --> Redis[(Redis)]
    API2 --> Redis
    API1 --> MySQL[(MySQL · ticket_db)]
    API2 --> MySQL
    API1 --> Kafka[Kafka · 订单 Topic]
    API2 --> Kafka
    Kafka --> Consumer[订单消费者]
    Consumer --> MySQL
    Consumer --> Redis
    API1 --> OSS[阿里云 OSS]
    API2 --> OSS
```

两个后端实例共用 Redis、数据库和 Kafka 消费组。Nginx 使用相同权重轮询，连接失败后临时摘除对应实例，并尝试另一个实例。

## 业务规则

- 一个演出可以有多个场次，每个场次独立设置开售时间、票价、库存和限购数量。
- 用户登录后购票，买家身份从服务端登录上下文取得。
- 每位买家在同一场次默认最多累计占用 3 张票，待支付与已支付数量合计参与限购。
- 同一持票人在同一场次最多占用一张有效或待支付门票。持票人可以与买家不同。
- 添加其他持票人时，通过完整手机号精确查找已注册用户，页面展示昵称、头像和脱敏手机号。
- 前端提交场次与持票人信息，服务端读取数据库票价并计算订单金额，金额统一以整数分保存。
- 同一买家的相同 `Idempotency-Key` 与相同请求内容返回同一个订单号。复用该 key 修改场次或持票人会被拒绝。
- 待支付订单的支付期限为 15 分钟。主动取消和超时关闭会归还库存、买家额度与持票资格。
- 买家可以管理整笔订单，持票人可以查看与自己相关的票项。

## 购票链路

```mermaid
sequenceDiagram
    participant U as 购票页面
    participant A as 订单接口
    participant R as Redis / Lua
    participant K as Kafka
    participant C as 订单消费者
    participant D as MySQL

    U->>A: POST /v1/orders + Idempotency-Key
    A->>R: 查询已有幂等记录
    alt 已有相同请求
        R-->>A: 原订单号
        A-->>U: 原订单号
    else 新请求
        A->>D: 查询历史幂等订单、场次及持票人
        A->>R: Lua 校验并预占库存、额度、资格
        R-->>A: 预占成功
        A->>K: 发送订单消息并等待发送确认
        K-->>A: 发送确认
        A-->>U: 返回订单号
        K->>C: 投递订单消息
        C->>D: 事务内检查幂等、扣库存、保存订单与门票
        D-->>C: 事务提交
        C-->>K: 监听方法完成后提交消费位点
        U->>A: GET /v1/orders/{orderNo}
        A->>D: 查询当前用户可见的订单
        D-->>A: 返回订单数据
        A-->>U: 订单详情
    end
```

### 请求幂等

服务端对幂等键计算摘要，并将排序后的持票人列表与场次组成请求摘要。相同持票人的填写顺序变化仍能识别为同一次请求。

请求先查询 Redis 幂等记录，未命中时查询历史数据库订单并回填。并发请求在 Lua 中再次检查幂等状态，只有一个请求成功预占，其他相同请求取得原订单号。

### 原子预占

`ticket-reserve.lua` 在一次脚本执行中完成库存校验、买家累计数量校验、持票人资格校验和资源预占，同时保存幂等记录与订单预占记录。

数据库落单时继续使用库存条件扣减、买家额度条件更新、持票人联合主键和订单幂等唯一索引进行约束。

### 异步落库

请求线程等待 Kafka 的发送确认，随后返回订单号。消费者通过后端应用中的 `@KafkaListener` 监听消息，再调用独立的事务方法保存订单和门票。消息以场次 ID 为 Kafka key，同一场次进入同一分区顺序消费。重复投递的消息会先检查已有订单，已释放的预占也会在落库前检查。消费失败后最多尝试 3 次，仍失败时先核对数据库，无订单才释放 Redis 预占；补偿失败会保留消息等待再次处理。

创建订单与查询订单使用独立接口。前端收到订单号后进入详情页，在订单尚未落库时进行短暂查询重试。

### 支付、取消与超时

模拟支付在事务中更新订单、门票与买家额度。取消和超时关闭复用同一套关闭逻辑，数据库提交后执行释放 Lua，原子归还 Redis 中的库存、额度与持票资格。

超时任务每轮完成后间隔 30 秒扫描，单轮最多处理 100 笔订单。每笔订单独立事务，取得行锁后重新检查状态，支持多个实例重复扫描。

## Redis 设计

| 场景 | 数据类型 | Key 示例 | 处理方式 |
| --- | --- | --- | --- |
| 登录验证码 | String | `cue:login:code:{phone}` | 六位验证码，2 分钟有效 |
| 登录态 | Hash | `cue:login:token:{token}` | 保存公开用户字段，请求时恢复至 ThreadLocal 并滑动续期 |
| 用户资料 | String | `cue:cache:user:profile:{userId}` | 修改资料后更新当前 token 字段，删除资料缓存 |
| 普通演出详情 | String | `cue:cache:event:{eventId}` | 缓存旁路查询、空值缓存、基础 TTL 加随机时间 |
| 热点演出集合 | Set | `cue:cache:event:hot:ids` | 标记使用热点查询策略的演出 |
| 热点演出详情 | String | `cue:cache:event:hot:{eventId}` | 数据与逻辑过期时间，过期后返回旧值并异步重建 |
| 缓存重建锁 | String | `cue:lock:event:hot:{eventId}` | 互斥控制同一演出的缓存重建 |
| 可售库存 | String | `cue:ticket:stock:{sessionId}` | 预热后通过 Lua 预占和释放 |
| 买家额度 | Hash | `cue:ticket:buyer:{sessionId}` | 买家 ID 对应当前占用数量 |
| 持票资格 | Hash | `cue:ticket:holder:{sessionId}` | 持票人 ID 对应占用订单号 |
| 下单幂等 | Hash | `cue:ticket:request:{buyerId}:{keyHash}` | 请求摘要、订单号和预占状态 |
| 订单预占 | Hash | `cue:ticket:reservation:{orderNo}` | 记录释放资源时所需的原始预占信息 |
| 用户关注 | Set | `cue:community:follows:{userId}` | 关注的用户 ID 集合 |
| 动态点赞 | ZSet | `cue:community:liked:{postId}` | 点赞用户及点赞时间 |
| 关注 Feed | ZSet | `cue:community:feed:{userId}` | 动态 ID 按发布时间排序 |
| 演出热度榜 | ZSet | `cue:event:rank:{period}` | 周期内有效关注数，60 秒缓存快照 |

登录态的空闲有效期由 `RedisConstants.LOGIN_USER_TTL` 控制，当前为 3000 分钟。请求结束后清理 ThreadLocal，避免线程复用时残留用户信息。

演出资料修改或删除时，在数据库事务提交后删除普通详情、热点详情及相关榜单缓存，由后续查询重建。库存与资格记录按预占、支付和释放状态维护。

## 社区与 Feed

社区采用推模式。用户发布动态后，先保存正文与媒体记录，事务提交成功后再将动态 ID 写入每位粉丝的 Redis 收件箱。

读取 Feed 时按时间倒序获取 ID，再批量查询正文、作者和图片，并保持收件箱中的顺序。分页使用 `max` 与 `offset` 处理相同毫秒内的多条动态，下一页传入上一页返回的 `minTime` 和 `offset`。

关注生效后发布的新动态进入收件箱。取关作者或删除动态后，读取阶段过滤对应内容。点赞、取消点赞、评论、删除评论、关注和取关分别使用独立接口。

图片先通过统一上传接口写入 OSS，得到 URL 后随动态或个人资料一起提交。删除动态时清理数据库中的媒体地址记录，OSS 文件按当前策略保留。

## 数据库

项目使用独立数据库 `ticket_db`，默认字符集为 `utf8mb4`，排序规则为 `utf8mb4_unicode_ci`。表间通过业务代码与索引维护逻辑关联。

| 分组 | 表 |
| --- | --- |
| 用户 | `tb_user`、`tb_user_info`、`tb_follow` |
| 演出 | `tb_event_category`、`tb_event`、`tb_venue`、`tb_event_session`、`tb_event_follow` |
| 购票 | `tb_ticket_order`、`tb_ticket`、`tb_session_buyer_quota`、`tb_session_holder_claim` |
| 社区 | `tb_event_post`、`tb_event_post_comment`、`tb_event_post_like`、`tb_event_post_media` |

订单表使用买家与幂等键联合唯一索引。持票资格表以场次与持票人作为联合主键。订单状态与支付期限的联合索引用于超时扫描。

完整建表脚本及已有物理外键的移除脚本位于数据库资源目录。[数据库脚本](Backend/cue-backend/src/main/resources/db)

## 仓库结构

```text
Cue/
├── Backend/
│   └── cue-backend/
│       ├── pom.xml
│       ├── docs/
│       └── src/
│           ├── main/
│           │   ├── java/com/land/cue/
│           │   │   ├── config/        MVC、Kafka 失败处理及其他配置
│           │   │   ├── controller/    HTTP 接口
│           │   │   ├── service/       业务处理
│           │   │   ├── mapper/        数据访问
│           │   │   ├── entity/        数据库实体
│           │   │   ├── dto/           请求与展示对象
│           │   │   ├── producer/      Kafka 订单生产者
│           │   │   ├── consumer/      Kafka 订单消费者
│           │   │   ├── task/          超时扫描
│           │   │   └── utils/         登录上下文、缓存与常量
│           │   └── resources/
│           │       ├── db/            数据库脚本
│           │       ├── lua/           预占与释放脚本
│           │       └── mapper/        联表查询与条件更新
│           └── test/                 缓存预热与 Topic 准备入口
├── Frontend/
│   ├── ticketing-web/                 Vue 前端源码
│   └── nginx-1.18.0/
│       ├── conf/                     反向代理和 MIME 配置
│       └── html/                     错误页及本地构建输出
├── reports/performance-20261211/     最终压测报告与汇总证据
├── 接口文档-Cue演出票务与社区平台.md
├── 设计稿-演出票务与社区数据库设计.md
└── 需求说明-演出活动票务平台.md
```

## 快速开始

以下命令以 Windows PowerShell 为例。Kafka 的 Topic 命令在 Broker 所在环境执行。

### 1. 准备环境

| 组件 | 本地运行准备 |
| --- | --- |
| JDK | Java 17 |
| Maven | 3.9+ |
| Node.js | 22.12+ 或 24 LTS |
| MySQL | 8.x，准备可创建 `ticket_db` 的账号 |
| Redis | 可连接的 Redis 实例，按配置选择逻辑库 |
| Kafka | 可连接的三 Broker 集群，用于下方三副本 Topic 示例 |
| OSS | 准备 Bucket、访问凭据以及浏览器可访问的图片 URL |
| Nginx | 将 Windows 程序文件放入 `Frontend/nginx-1.18.0`，使用仓库中的配置 |

Nginx 程序可从官网下载。[Nginx 下载](https://nginx.org/en/download.html)

```powershell
git clone https://github.com/Landelos1/Cue.git
cd Cue
```

### 2. 创建数据库

使用 MySQL 客户端或 IDEA 数据库工具执行以下脚本，它会创建 `ticket_db` 与 16 张项目表。

```text
Backend/cue-backend/src/main/resources/db/ticketing-schema-v1.sql
```

在 MySQL 命令行中可以使用 `SOURCE`，将路径替换为自己的项目路径。

```sql
SOURCE E:/project/Cue/Backend/cue-backend/src/main/resources/db/ticketing-schema-v1.sql;
```

<details>
<summary>为新建数据库准备一场可购买的演示演出</summary>

下面的 SQL 创建演出分类、场馆、演出和一个 120 张库存的场次。保存查询结果中的场次 ID，后续用于购票和库存核对。

```sql
USE ticket_db;

INSERT INTO tb_event_category (name, sort_order, status)
VALUES ('现场演出', 1, 1)
ON DUPLICATE KEY UPDATE id = LAST_INSERT_ID(id);
SET @cue_category_id = LAST_INSERT_ID();

INSERT INTO tb_venue (name, city, address, status)
VALUES ('Cue Live House', '杭州', '演示场馆地址', 1);
SET @cue_venue_id = LAST_INSERT_ID();

INSERT INTO tb_event (category_id, title, subtitle, description, organizer, status)
VALUES (@cue_category_id, 'Cue · 城市现场', '演示乐队专场',
        '用于体验演出详情、场次购票和订单流程。', 'Cue', 1);
SET @cue_event_id = LAST_INSERT_ID();

INSERT INTO tb_event_session
    (event_id, venue_id, start_time, sale_start_time, sale_end_time,
     ticket_price, total_stock, available_stock, purchase_limit, status)
VALUES
    (@cue_event_id, @cue_venue_id, DATE_ADD(NOW(), INTERVAL 30 DAY),
     DATE_SUB(NOW(), INTERVAL 1 HOUR), DATE_ADD(NOW(), INTERVAL 29 DAY),
     19900, 120, 120, 3, 1);

SELECT @cue_event_id AS event_id, LAST_INSERT_ID() AS session_id;
```

</details>

### 3. 配置本地连接与凭据

主配置位于 `application.yml`，默认激活 `dev`，并导入 `application-kafka.yml`。先从公开模板生成自己的本地配置。

```powershell
cd Backend/cue-backend
Copy-Item src/main/resources/application-dev.example.yml src/main/resources/application-dev.yml
Copy-Item src/main/resources/application-kafka.example.yml src/main/resources/application-kafka.yml
```

模板从环境变量读取凭据。在启动后端的终端中设置实际值，使用 IDEA 时在运行配置的环境变量中填写。

```powershell
$env:CUE_DB_PASSWORD = '<本地 MySQL 密码>'
$env:CUE_REDIS_PASSWORD = '<本地 Redis 密码>'
$env:CUE_OSS_ACCESS_KEY_ID = '<本地 OSS AccessKey ID>'
$env:CUE_OSS_ACCESS_KEY_SECRET = '<本地 OSS AccessKey Secret>'
$env:CUE_KAFKA_BOOTSTRAP_SERVERS = '127.0.0.1:9092,127.0.0.1:9093,127.0.0.1:9094'
```

根据自己的服务地址调整主配置，或通过下列环境变量覆盖对应连接属性。

| 环境变量 | 对应配置 |
| --- | --- |
| `SPRING_DATASOURCE_URL` | MySQL JDBC URL |
| `SPRING_DATASOURCE_USERNAME` | MySQL 用户名 |
| `SPRING_DATA_REDIS_HOST` | Redis 主机 |
| `SPRING_DATA_REDIS_PORT` | Redis 端口 |
| `SPRING_DATA_REDIS_DATABASE` | Redis 逻辑库 |
| `CUE_OSS_ENDPOINT` | OSS Endpoint |
| `CUE_OSS_BUCKET_NAME` | OSS Bucket 名称 |

本地 `application-dev.yml`、`application-kafka.yml`、环境变量文件和私钥文件由 `.gitignore` 排除。公开模板只保存环境变量引用。

### 4. 准备订单 Topic

订单生产者和消费者共用 `cue-ticket-order`，消费组为 `cue-order-group`。下方配置使用 3 个分区、3 个副本与 `min.insync.replicas=2`。

```bash
bin/kafka-topics.sh --bootstrap-server 127.0.0.1:9092 --create --if-not-exists --topic cue-ticket-order --partitions 3 --replication-factor 3 --config min.insync.replicas=2
```

生产者开启 `acks=all` 与 `enable.idempotence=true`。消费者关闭自动提交，监听容器采用 `ack-mode=record`，业务方法成功完成后提交消费位点。

也可以通过 `KafkaTopicTest` 手动创建和查看 Topic，具体开关见测试类中的注释。

### 5. 预热购票库存

在首次开放场次购票前，执行手动预热入口，读取数据库可售库存并准备 Redis 购票数据。

```powershell
mvn "-Dtest=TicketPurchaseSetupTest" "-Dcue.purchase.setup=true" test
```

该命令预热所有可售场次。指定单个场次时，追加 `-Dcue.purchase.session=场次ID`。预热入口会写入数据库和 Redis，维护时应暂停对应场次的购票请求。

普通演出详情由查询自动建立缓存。需要体验热点逻辑过期时，在 `EventCacheTest.preheatHotEvent` 中填写已有演出 ID，再单独执行该方法。

### 6. 启动后端

通过 IDEA 打开 `Backend/cue-backend/pom.xml`，选择 JDK 17，运行 `CueApplication`。命令行也可以启动。

```powershell
mvn spring-boot:run
```

默认后端端口为 `8081`。启动第二个实例时，可以在第二个终端执行以下命令。

```powershell
mvn spring-boot:run "-Dspring-boot.run.arguments=--server.port=8083"
```

打包命令如下。缓存预热与 Topic 准备测试可按前面的独立入口执行。

```powershell
mvn -DskipTests package
```

### 7. 启动前端

在项目根目录另开终端执行以下命令。

```powershell
cd Frontend/ticketing-web
npm ci
npm run dev
```

开发页面地址为 `http://localhost:5173`，`/api` 代理到 `http://127.0.0.1:8081`。

前端支持三种数据模式，可在本地 `.env.local` 中设置 `VITE_DATA_MODE`。

| 模式 | 行为 |
| --- | --- |
| `api` | 使用后端接口，展示接口异常 |
| `auto` | 默认模式，允许部分接口异常时切换至本地体验数据，并显示数据来源提示 |
| `demo` | 使用浏览器本地体验数据 |

完整联调时可以使用以下配置。实际后端登录从开发日志查看验证码，本地体验模式的验证码为 `246810`。

```dotenv
VITE_API_BASE=/api
VITE_DATA_MODE=api
```

### 8. 通过 Nginx 访问

构建会将静态文件写入 `Frontend/nginx-1.18.0/html/cue`。

```powershell
npm run build
cd ../nginx-1.18.0
New-Item -ItemType Directory -Path logs,temp -Force | Out-Null
.\nginx.exe -t
Start-Process -FilePath .\nginx.exe -WorkingDirectory (Get-Location).Path -WindowStyle Hidden
```

浏览器访问 `http://localhost:8082`。已有 Nginx 进程时，配置修改后执行以下命令重载。

```powershell
.\nginx.exe -s reload
```

Nginx 将浏览器请求中的 `/api` 前缀移除后转发给后端。前端页面路由通过 `try_files` 回退到 `index.html`，支持直接刷新订单、社区和详情页。

## 接口概览

以下为后端路径。通过 Nginx 访问时统一增加 `/api` 前缀，登录态在 `authorization` 请求头传入原始 token。

| 功能 | 方法与路径 |
| --- | --- |
| 验证码与登录 | `POST /user/code`、`POST /user/login`、`POST /user/logout` |
| 当前用户 | `GET /user/me` |
| 个人中心 | `GET /v1/users/me/summary`、`GET /v1/users/me/followed-events`、`PUT /v1/users/me/profile` |
| 持票人查询 | `GET /v1/users/ticket-holder?phone=...` |
| 演出与场次 | `GET /v1/events`、`GET /v1/events/{eventId}`、`GET /v1/events/{eventId}/sessions` |
| 演出关注 | `GET /v1/events/{eventId}/follow`、`PUT /v1/events/{eventId}/follow`、`DELETE /v1/events/{eventId}/follow` |
| 热度榜 | `GET /v1/events/hot` |
| 创建订单 | `POST /v1/orders`，请求头携带 `Idempotency-Key` |
| 查询订单 | `GET /v1/orders`、`GET /v1/orders/{orderNo}` |
| 支付与取消 | `POST /v1/orders/{orderNo}/mock-payment`、`POST /v1/orders/{orderNo}/cancel` |
| 社区动态 | `GET /v1/community/posts/hot`、`GET /v1/community/posts/{postId}`、`POST /v1/community/posts`、`DELETE /v1/community/posts/{postId}` |
| 点赞 | `PUT /v1/community/posts/{postId}/like`、`DELETE /v1/community/posts/{postId}/like` |
| 评论 | `GET /v1/community/posts/{postId}/comments`、`POST /v1/community/posts/{postId}/comments`、`DELETE /v1/community/posts/{postId}/comments/{commentId}` |
| 用户关注 | `PUT /v1/follows/{userId}`、`DELETE /v1/follows/{userId}`、`GET /v1/follows/{userId}/status` |
| 关注动态流 | `GET /v1/community/feed` |
| 上传图片 | `POST /upload/image`，表单字段为 `file` |

统一响应包含 `success`、`errorMsg`、`data` 与 `total`。创建订单成功时，`data` 为订单号。

```json
{
  "success": true,
  "errorMsg": null,
  "data": "CUE...",
  "total": null
}
```

接口字段和原始需求记录可在项目文档中查看。[接口文档](接口文档-Cue演出票务与社区平台.md) · [数据库设计](设计稿-演出票务与社区数据库设计.md) · [需求说明](需求说明-演出活动票务平台.md)

## 代码导读

| 主题 | 阅读入口 |
| --- | --- |
| HTTP 订单接口 | [TicketOrderController](Backend/cue-backend/src/main/java/com/land/cue/controller/TicketOrderController.java) |
| 幂等、异步下单、支付和关闭 | [TicketOrderServiceImpl](Backend/cue-backend/src/main/java/com/land/cue/service/impl/TicketOrderServiceImpl.java) |
| Redis 预热、预占与释放 | [TicketReservationService](Backend/cue-backend/src/main/java/com/land/cue/service/TicketReservationService.java) |
| 原子脚本 | [预占 Lua](Backend/cue-backend/src/main/resources/lua/ticket-reserve.lua) · [释放 Lua](Backend/cue-backend/src/main/resources/lua/ticket-release.lua) |
| 消息投递、消费与失败补偿 | [TicketOrderProducer](Backend/cue-backend/src/main/java/com/land/cue/producer/TicketOrderProducer.java) · [TicketOrderListener](Backend/cue-backend/src/main/java/com/land/cue/consumer/TicketOrderListener.java) · [KafkaConsumerConfig](Backend/cue-backend/src/main/java/com/land/cue/config/KafkaConsumerConfig.java) |
| 超时扫描 | [TicketOrderTimeoutTask](Backend/cue-backend/src/main/java/com/land/cue/task/TicketOrderTimeoutTask.java) |
| 普通与热点详情缓存 | [EventServiceImpl](Backend/cue-backend/src/main/java/com/land/cue/service/impl/EventServiceImpl.java) · [CacheClient](Backend/cue-backend/src/main/java/com/land/cue/utils/CacheClient.java) |
| 发布与关注 Feed | [EventPostServiceImpl](Backend/cue-backend/src/main/java/com/land/cue/service/impl/EventPostServiceImpl.java) · [FeedService](Backend/cue-backend/src/main/java/com/land/cue/service/FeedService.java) |
| 前端请求封装 | [api.js](Frontend/ticketing-web/src/api.js) |
| 前端路由与页面 | [router.js](Frontend/ticketing-web/src/router.js) · [views](Frontend/ticketing-web/src/views) |

## 压力测试

2026-12-11 使用 JMeter 5.6.3 进行两轮对比：第一轮直连两个后端实例；恢复数据后，第二轮通过 Rocky9 虚拟机中的 Nginx 访问相同实例。混合读每档运行 45 秒，5 秒逐步加压。

| 混合读并发 | 直连 RPS / P95 | 经 Nginx RPS / P95 | 异常请求 |
| --- | --- | --- | --- |
| 50 VU | 7,313 / 11 ms | 5,133 / 13 ms | 0 |
| 150 VU | 7,760 / 26 ms | 5,096 / 70 ms | 0 |
| 300 VU | 8,016 / 56 ms | 5,224 / 114 ms | 0 |

60 VU 异步下单两轮各受理 12,000 单，HTTP 受理约 455 单/秒，P95 为 17–18 ms；最后一个响应后 Kafka 分别约 94 秒、69 秒排空。**HTTP 受理不等于订单已落库。** 预热连接后，500 个并发请求竞争 120 张票，两轮均售出 120 张，Redis 与数据库库存一致；同幂等键 200 次并发只创建 1 单，100 次同持票人竞争只有 1 次成功。

边界也应一起看：500 个冷连接同时直连后端时有 219 次连接异常，经 Nginx 同场景无异常；错误原因尚未被唯一定位。单场次消息顺序进入同一 Kafka 分区，高写入量时会出现消费积压。这是在开发机与虚拟机上的实测，不代表生产容量。

[最终压测报告 PDF](reports/performance-20261211/Cue-最终压力测试报告.pdf) · [文字版](reports/performance-20261211/Cue-最终压力测试报告.md) · [聚合指标与核验数据](reports/performance-20261211/evidence/final-test-results.json)

## 验证购票链路

可以使用 JMeter 组织并发请求，每位测试用户分别准备登录 token 和请求标识。库存预热后再发起请求，并在 Kafka 消费完成后核对数据库。

| 场景 | 核对内容 |
| --- | --- |
| 多用户竞争有限库存 | 已受理数量、最终订单数量、Redis 库存和数据库库存 |
| 同 key 并发重试 | 返回同一个订单号，只产生一次预占和一笔订单 |
| 同 key 更换请求内容 | 返回幂等冲突 |
| 不同买家选择同一持票人 | 同场次只产生一份持票资格 |
| 单个买家累计购票 | 待支付和已支付数量合计受限购规则约束 |
| 重复支付、重复取消 | 订单状态、额度与库存保持一致 |
| 超时关闭与支付交错 | 行锁和状态复查后只执行可接受的状态转换 |
| Kafka 重复投递 | 已有订单被识别，库存与门票保持一致 |

记录结果时同时保留并发数、请求总数、响应时间、吞吐量、运行环境与最终数据核对结果。

## 后续完善

- Kafka 发送结果不确定时的订单核对与持续补偿。
- 数据库已提交、Redis 回补失败后的自动核对与重试。
- Redis 数据恢复后的 Feed 重建与关注推送补偿。

这些异常恢复方向可以继续围绕现有订单号、预占记录和数据库状态逐步完善。
