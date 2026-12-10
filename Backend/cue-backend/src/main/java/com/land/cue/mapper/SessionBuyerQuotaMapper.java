package com.land.cue.mapper;

import org.apache.ibatis.annotations.*;

/** 买家场次额度：待支付 + 已支付合计不得超过场次限购数。 */
public interface SessionBuyerQuotaMapper {

    @Insert("""
            INSERT INTO tb_session_buyer_quota(session_id, buyer_user_id)
            VALUES(#{sessionId}, #{buyerId})
            ON DUPLICATE KEY UPDATE buyer_user_id = VALUES(buyer_user_id)
            """)
    int ensureExists(@Param("sessionId") Long sessionId, @Param("buyerId") Long buyerId);

    /** 条件更新直接检查累计额度，数据库层同样不能超限。 */
    @Update("""
            UPDATE tb_session_buyer_quota
            SET reserved_quantity = reserved_quantity + #{quantity}
            WHERE session_id = #{sessionId} AND buyer_user_id = #{buyerId}
              AND reserved_quantity + active_quantity + #{quantity} <= #{limit}
            """)
    int reserve(@Param("sessionId") Long sessionId, @Param("buyerId") Long buyerId,
                @Param("quantity") int quantity, @Param("limit") int limit);

    @Update("""
            UPDATE tb_session_buyer_quota
            SET reserved_quantity = reserved_quantity - #{quantity},
                active_quantity = active_quantity + #{quantity}
            WHERE session_id = #{sessionId} AND buyer_user_id = #{buyerId}
              AND reserved_quantity >= #{quantity}
            """)
    int confirmPayment(@Param("sessionId") Long sessionId, @Param("buyerId") Long buyerId,
                       @Param("quantity") int quantity);

    @Update("""
            UPDATE tb_session_buyer_quota SET reserved_quantity = reserved_quantity - #{quantity}
            WHERE session_id = #{sessionId} AND buyer_user_id = #{buyerId}
              AND reserved_quantity >= #{quantity}
            """)
    int release(@Param("sessionId") Long sessionId, @Param("buyerId") Long buyerId,
                @Param("quantity") int quantity);

    /** 在暂停该场次写入、持有场次行锁时，从已有订单恢复额度。 */
    @Delete("DELETE FROM tb_session_buyer_quota WHERE session_id = #{sessionId}")
    int clearSession(Long sessionId);

    @Insert("""
            INSERT INTO tb_session_buyer_quota
                (session_id, buyer_user_id, reserved_quantity, active_quantity)
            SELECT session_id, buyer_user_id,
                   SUM(CASE WHEN status = 0 THEN quantity ELSE 0 END),
                   SUM(CASE WHEN status = 1 THEN quantity ELSE 0 END)
            FROM tb_ticket_order WHERE session_id = #{sessionId} AND status IN (0, 1)
            GROUP BY session_id, buyer_user_id
            """)
    int rebuildSession(Long sessionId);
}
