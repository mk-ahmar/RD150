package com.rd150.webapp.repository;

import com.rd150.webapp.model.UserSession;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserSessionRepository extends JpaRepository<UserSession, String> {

    @Query("""
        select distinct s.user.id
        from UserSession s
        where s.user.id in :userIds
          and s.expiresAt > :now
        """)
    List<Long> findActiveUserIds(
        @Param("userIds") Collection<Long> userIds,
        @Param("now") Instant now
    );

    @Modifying
    @Query("delete from UserSession s where s.expiresAt <= :now")
    void deleteExpired(@Param("now") Instant now);

    @Modifying
    @Query("delete from UserSession s where s.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);

    @Modifying
    @Query("delete from UserSession s where s.user.id = :userId and s.tokenHash <> :keepTokenHash")
    void deleteOtherSessionsForUser(
        @Param("userId") Long userId,
        @Param("keepTokenHash") String keepTokenHash
    );
}
