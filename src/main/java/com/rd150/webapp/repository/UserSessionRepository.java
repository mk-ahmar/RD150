package com.rd150.webapp.repository;

import com.rd150.webapp.model.UserSession;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserSessionRepository extends JpaRepository<UserSession, String> {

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
