package com.land.cue.mapper;

import org.apache.ibatis.annotations.*;

/** 表的联合主键保证一个持票人在同一场次只能占用一张票。 */
public interface SessionHolderClaimMapper {

    @Insert("""
            INSERT INTO tb_session_holder_claim(session_id, holder_user_id, ticket_id)
            VALUES(#{sessionId}, #{holderId}, #{ticketId})
            """)
    int claim(@Param("sessionId") Long sessionId, @Param("holderId") Long holderId,
              @Param("ticketId") Long ticketId);

    @Delete("""
            DELETE c FROM tb_session_holder_claim c
            JOIN tb_ticket t ON t.id = c.ticket_id WHERE t.order_id = #{orderId}
            """)
    int releaseOrder(Long orderId);

    @Delete("DELETE FROM tb_session_holder_claim WHERE session_id = #{sessionId}")
    int clearSession(Long sessionId);

    @Insert("""
            INSERT INTO tb_session_holder_claim(session_id, holder_user_id, ticket_id)
            SELECT session_id, holder_user_id, id FROM tb_ticket
            WHERE session_id = #{sessionId} AND status IN (0, 1, 2)
            """)
    int rebuildSession(Long sessionId);
}
