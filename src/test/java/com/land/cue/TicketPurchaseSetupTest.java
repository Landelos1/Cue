package com.land.cue;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.land.cue.entity.EventSession;
import com.land.cue.mapper.EventSessionMapper;
import com.land.cue.service.TicketReservationService;
import com.land.cue.utils.EventStatusConstants;
import com.land.cue.utils.RedisConstants;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * 统一的手动预热入口，默认跳过，维护期间暂停购票后运行。
 * 开启 cue.purchase.setup=true；可用 cue.purchase.session=7 指定单个场次。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {"logging.level.root=WARN", "logging.level.com.land.cue.mapper=WARN"})
@EnabledIfSystemProperty(named = "cue.purchase.setup", matches = "true")
class TicketPurchaseSetupTest {
    @Resource
    private TicketReservationService reservationService;

    @Resource
    private EventSessionMapper sessionMapper;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Test
    void initializeSessions() {
        // 1. 指定 ID 则只预热该场次，否则预热全部可售场次
        QueryWrapper<EventSession> query = new QueryWrapper<>();
        String sessionId = System.getProperty("cue.purchase.session");
        if (sessionId == null) {
            query.eq("status", EventStatusConstants.ON_SALE);
        } else {
            query.eq("id", Long.parseLong(sessionId));
        }
        var sessions = sessionMapper.selectList(query);
        assertFalse(sessions.isEmpty(), "没有找到需要预热的场次");

        // 2. 从数据库恢复库存和购票资格，已有完整缓存时不覆盖
        for (EventSession session : sessions) {
            reservationService.initializeSession(session.getId());
            // 维护期间没有购票写入，初始化后库存必须与原数据库可售数相同。
            assertEquals(session.getAvailableStock().toString(), stringRedisTemplate.opsForValue()
                    .get(RedisConstants.TICKET_STOCK_KEY + session.getId()));
            assertEquals("1", stringRedisTemplate.opsForValue()
                    .get(RedisConstants.TICKET_READY_KEY + session.getId()));
            assertEquals("1", stringRedisTemplate.opsForHash()
                    .get(RedisConstants.TICKET_BUYER_KEY + session.getId(), "_initialized"));
            assertEquals("1", stringRedisTemplate.opsForHash()
                    .get(RedisConstants.TICKET_HOLDER_KEY + session.getId(), "_initialized"));
            System.out.printf("Purchase data ready: session=%s, available=%s%n",
                    session.getId(), session.getAvailableStock());
        }
    }
}
