package com.rd150.webapp.repository;

import com.rd150.webapp.model.ChatMessage;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    @Query("""
        select m from ChatMessage m
        join fetch m.sender
        left join fetch m.replyTo rt
        left join fetch rt.sender
        where m.chatRequest.id = :chatRequestId
        order by m.id desc
        """)
    List<ChatMessage> findLatestByChatRequestId(
        @Param("chatRequestId") Long chatRequestId,
        Pageable pageable
    );

    @Query("""
        select m from ChatMessage m
        join fetch m.sender
        left join fetch m.replyTo rt
        left join fetch rt.sender
        where m.chatRequest.id = :chatRequestId and m.id < :beforeId
        order by m.id desc
        """)
    List<ChatMessage> findOlderByChatRequestId(
        @Param("chatRequestId") Long chatRequestId,
        @Param("beforeId") Long beforeId,
        Pageable pageable
    );

    @Query("""
        select m from ChatMessage m
        join fetch m.sender
        left join fetch m.replyTo rt
        left join fetch rt.sender
        where m.chatRequest.id = :chatRequestId and m.id > :afterId
        order by m.id asc
        """)
    List<ChatMessage> findNewerByChatRequestId(
        @Param("chatRequestId") Long chatRequestId,
        @Param("afterId") Long afterId,
        Pageable pageable
    );

    @Query("""
        select m from ChatMessage m
        join fetch m.sender
        where m.chatRequest.id in :requestIds
          and m.id in (
              select max(m2.id) from ChatMessage m2
              where m2.chatRequest.id in :requestIds
              group by m2.chatRequest.id
          )
        """)
    List<ChatMessage> findLatestForRequests(@Param("requestIds") List<Long> requestIds);

    Optional<ChatMessage> findTopByChatRequestIdOrderByIdDesc(Long chatRequestId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update ChatMessage m
        set m.deliveredAt = :now
        where m.deliveredAt is null
          and m.sender.id <> :recipientId
          and m.chatRequest.id in (
            select r.id from ChatRequest r
            where (r.userLowId = :recipientId or r.userHighId = :recipientId)
              and r.status = com.rd150.webapp.model.ChatRequestStatus.ACCEPTED
          )
        """)
    int markIncomingDeliveredForUser(
        @Param("recipientId") Long recipientId,
        @Param("now") Instant now
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update ChatMessage m
        set m.deliveredAt = :now
        where m.chatRequest.id = :chatRequestId
          and m.sender.id <> :recipientId
          and m.deliveredAt is null
        """)
    int markConversationDelivered(
        @Param("chatRequestId") Long chatRequestId,
        @Param("recipientId") Long recipientId,
        @Param("now") Instant now
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update ChatMessage m
        set m.deliveredAt = coalesce(m.deliveredAt, :now),
            m.readAt = :now
        where m.chatRequest.id = :chatRequestId
          and m.sender.id <> :recipientId
          and m.readAt is null
        """)
    int markAllUnreadInConversation(
        @Param("chatRequestId") Long chatRequestId,
        @Param("recipientId") Long recipientId,
        @Param("now") Instant now
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update ChatMessage m
        set m.deliveredAt = coalesce(m.deliveredAt, :now),
            m.readAt = :now
        where m.chatRequest.id = :chatRequestId
          and m.sender.id <> :recipientId
          and m.id <= :upToId
          and m.readAt is null
        """)
    int markUnreadInConversationUpTo(
        @Param("chatRequestId") Long chatRequestId,
        @Param("recipientId") Long recipientId,
        @Param("upToId") Long upToId,
        @Param("now") Instant now
    );

    @Query("""
        select coalesce(max(m.id), 0)
        from ChatMessage m
        where m.chatRequest.id = :chatRequestId
          and m.sender.id = :senderId
          and m.deliveredAt is not null
        """)
    Long findMaxDeliveredId(
        @Param("chatRequestId") Long chatRequestId,
        @Param("senderId") Long senderId
    );

    @Query("""
        select coalesce(max(m.id), 0)
        from ChatMessage m
        where m.chatRequest.id = :chatRequestId
          and m.sender.id = :senderId
          and m.readAt is not null
        """)
    Long findMaxReadId(
        @Param("chatRequestId") Long chatRequestId,
        @Param("senderId") Long senderId
    );
}
