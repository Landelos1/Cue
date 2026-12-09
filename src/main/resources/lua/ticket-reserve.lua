-- 返回值：0 成功；1 未初始化；2 库存不足；3 数量错误；4 买家超限；
--         5 持票人重复；6 相同请求处理中；7 同一幂等键对应不同内容

-- 1. 参数列表，顺序和 Java 调用 execute 时保持一致
local buyerId = ARGV[1]                 -- 买家 ID，保留字符串，避免大整数精度丢失
local quantity = tonumber(ARGV[2])      -- 购买数量
local purchaseLimit = tonumber(ARGV[3]) -- 场次累计限购数
local requestHash = ARGV[4]             -- 请求内容摘要
local orderNo = ARGV[5]                 -- 本次生成的订单号
local holderJson = ARGV[6]              -- 持票人 ID 列表的 JSON

-- 2. 数据 Key，通过 KEYS 传入
local stockKey = KEYS[1]       -- String：库存
local buyerKey = KEYS[2]       -- Hash：买家累计占用张数
local holderKey = KEYS[3]      -- Hash：持票人对应的占用订单号
local requestKey = KEYS[4]     -- Hash：本次请求记录
local reservationKey = KEYS[5] -- Hash：本订单的预占记录
local readyKey = KEYS[6]       -- String：初始化标记

-- 3. 校验购买数量和持票人，下面通过所有校验之后才修改资源
if not quantity or quantity < 1 or quantity ~= math.floor(quantity)
        or not purchaseLimit or quantity > purchaseLimit then
    return 3
end

local holderIds = cjson.decode(holderJson)
if #holderIds ~= quantity then
    return 3
end
local seen = {}
for _, holderId in ipairs(holderIds) do
    if seen[holderId] then
        return 3
    end
    seen[holderId] = true
end

-- 4. 检查请求是否重复，重复请求不能再次扣库存
local previousHash = redis.call('hget', requestKey, 'requestHash')
if previousHash then
    if previousHash ~= requestHash then
        return 7 -- 同一个幂等键不能换场次或持票人
    end
    if redis.call('hget', requestKey, 'state') ~= 'RELEASED' then
        return 6 -- 已经预占或落库，交给 Java 查询原订单
    end
    -- RELEASED 表示上次创建已回滚并释放，允许同内容重新尝试
end

-- 5. 检查完整购票数据是否已经初始化
if redis.call('get', readyKey) ~= '1' then
    return 1
end
if redis.call('hget', buyerKey, '_initialized') ~= '1'
        or redis.call('hget', holderKey, '_initialized') ~= '1' then
    return 1
end
local stock = tonumber(redis.call('get', stockKey))
if not stock then
    return 1
end

-- 6. 判断库存是否充足
if stock < quantity then
    return 2
end

-- 7. 判断买家累计数量是否超限，待支付和已支付都计入
local bought = tonumber(redis.call('hget', buyerKey, buyerId) or '0')
if bought + quantity > purchaseLimit then
    return 4
end

-- 8. 判断每个持票人是否已经占用了该场次门票
for _, holderId in ipairs(holderIds) do
    if redis.call('hexists', holderKey, holderId) == 1 then
        return 5
    end
end

-- 9. 校验全部通过，扣库存、占买家额度、记录持票资格
redis.call('decrby', stockKey, quantity)
redis.call('hincrby', buyerKey, buyerId, quantity)
for _, holderId in ipairs(holderIds) do
    redis.call('hset', holderKey, holderId, orderNo)
end

-- 10. 保存请求与预占记录，失败或取消时据此释放；是否落库由 Java 查询数据库
redis.call('hset', requestKey,
    'requestHash', requestHash, 'orderNo', orderNo, 'state', 'RESERVED')
redis.call('hset', reservationKey,
    'state', 'RESERVED', 'buyerId', buyerId, 'quantity', ARGV[2],
    'holders', holderJson, 'orderNo', orderNo)
return 0
