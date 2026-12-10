# Cue · 演出票务前端

Vue 3 + Vite + Vue Router 前端。页面按演出发现、场次选择、确认购票、票夹、社区和个人中心拆分；请求集中在 src/api.js，组件不直接拼接 HTTP 请求。

## 本地运行

运行 npm install，然后运行 npm run dev。开发服务器默认使用 http://localhost:5173，/api 会代理至 http://127.0.0.1:8081。

## 构建与 Nginx

运行 npm run build。构建输出到 ../nginx-1.18.0/html/cue，现有 Nginx 站点继续使用 http://localhost:8082/。Nginx 站点将未知路由回退到 index.html，以支持刷新 /events/1、/orders 等页面。

## 数据来源

VITE_DATA_MODE=auto 会先请求后端；接口暂不可用时切换到明确标注的本地体验数据，方便检查页面流程。接口恢复后刷新页面会重新探测。设置 VITE_DATA_MODE=api 可关闭本地回退；设置 demo 可强制使用体验数据。

演示验证码为 246810。演示账号、订单和互动只存在当前浏览器的 localStorage，不会写入 MySQL。真正联调时，后端仍须重新校验登录、限购、持票人、库存和订单状态。

## 当前接口契约

前端 API 服务调用：

- GET /api/v1/events、GET /api/v1/events/hot
- GET /api/v1/events/{eventId}、GET /api/v1/events/{eventId}/sessions
- PUT/DELETE /api/v1/events/{eventId}/follow
- POST /api/user/code、POST /api/user/login、GET /api/user/me
- POST /api/v1/orders，使用 Idempotency-Key 请求头提交；GET /api/v1/orders
- POST /api/v1/orders/{orderNo}/mock-payment、POST /api/v1/orders/{orderNo}/cancel
- /api/v1/community/*、/api/v1/follows/* 和个人资料接口

当前已接入演出、订单、社区、用户资料和统一图片上传接口。项目的环境配置、库存预热、Kafka Topic 与启动步骤见根目录的 [README](../../README.md)。
