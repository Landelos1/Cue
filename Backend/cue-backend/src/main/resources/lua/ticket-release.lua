-- 返回值：0 释放成功；1 已释放；2 预占记录不存在或订单不符；3 资源异常

-- 1. 参数列表
local orderNo = ARGV[1]      -- 要释放资源的订单号
local releasedState = ARGV[2] -- RELEASED：创建回滚；CANCELLED：订单取消

-- 2. 数据 Key
local stockKey = KEYS[1]
local buyerKey = KEYS[2]
local holderKey = KEYS[3]
local reservationKey = KEYS[4]
local requestKey = KEYS[5]

-- 3. 先确认预占记录属于当前订单，不能替别的订单释放资源
if redis.call('hget', reservationKey, 'orderNo') ~= orderNo then
    return 2
end

-- 4. 已经释放过则直接返回，防止重复增加库存
local state = redis.call('hget', reservationKey, 'state')
if state == 'RELEASED' or state == 'CANCELLED' then
    return 1
end

-- 5. 从预占记录读取当时实际占用的资源
local buyerId = redis.call('hget', reservationKey, 'buyerId')
local quantity = tonumber(redis.call('hget', reservationKey, 'quantity'))
local holderIds = cjson.decode(redis.call('hget', reservationKey, 'holders'))
local bought = tonumber(redis.call('hget', buyerKey, buyerId) or '0')

-- 6. 校验完整性，库存丢失或额度异常时不盲目回补
if not tonumber(redis.call('get', stockKey)) or bought < quantity then
    return 3
end
for _, holderId in ipairs(holderIds) do
    if redis.call('hget', holderKey, holderId) ~= orderNo then
        return 3
    end
end

-- 7. 归还库存、买家额度和持票资格，并记录已释放状态
redis.call('incrby', stockKey, quantity)
local remaining = redis.call('hincrby', buyerKey, buyerId, -quantity)
if remaining == 0 then
    redis.call('hdel', buyerKey, buyerId) -- 已无占用时删除该买家记录
end
for _, holderId in ipairs(holderIds) do
    redis.call('hdel', holderKey, holderId)
end
redis.call('hset', reservationKey, 'state', releasedState)

-- 8. 同一请求回滚后可能已重试，旧回调只能修改自己的请求记录
if redis.call('hget', requestKey, 'orderNo') == orderNo then
    redis.call('hset', requestKey, 'state', releasedState)
end
return 0
