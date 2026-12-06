package com.rd150.webapp.repository;

import com.rd150.webapp.model.ChatRequest;
import com.rd150.webapp.model.ChatRequestStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatRequestRepository extends JpaRepository<ChatRequest, Long> {

    Optional<ChatRequest> findByUserLowIdAndUserHighId(Long userLowId, Long userHighId);

    List<ChatRequest> findByRecipientIdAndStatusOrderByCreatedAtDesc(
        Long recipientId,
        ChatRequestStatus status
    );

    List<ChatRequest> findBySenderIdAndStatusOrderByCreatedAtDesc(
        Long senderId,
        ChatRequestStatus status
    );

    @Query("""
        select r from ChatRequest r
        where (r.userLowId = :userId or r.userHighId = :userId) and r.status = :status
        order by coalesce(r.respondedAt, r.createdAt) desc
        """)
    List<ChatRequest> findAllForUserWithStatus(
        @Param("userId") Long userId,
        @Param("status") ChatRequestStatus status
    );

    @Query("select r from ChatRequest r where r.userLowId = :userId or r.userHighId = :userId")
    List<ChatRequest> findAllForUser(@Param("userId") Long userId);
}
