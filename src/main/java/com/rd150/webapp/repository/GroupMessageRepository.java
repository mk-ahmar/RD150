package com.rd150.webapp.repository;

import com.rd150.webapp.model.GroupMessage;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GroupMessageRepository extends JpaRepository<GroupMessage, Long> {

    @Query("""
        select m from GroupMessage m
        join fetch m.sender
        left join fetch m.replyTo rt
        left join fetch rt.sender
        where m.group.id = :groupId
        order by m.id asc
        """)
    List<GroupMessage> findByGroupIdOrderByIdAsc(@Param("groupId") Long groupId);

    @Query("""
        select m from GroupMessage m
        join fetch m.sender
        left join fetch m.replyTo rt
        left join fetch rt.sender
        where m.group.id = :groupId
          and m.id > :afterId
        order by m.id asc
        """)
    List<GroupMessage> findByGroupIdAndIdGreaterThanOrderByIdAsc(
        @Param("groupId") Long groupId,
        @Param("afterId") Long afterId
    );

    Optional<GroupMessage> findTopByGroupIdOrderByIdDesc(Long groupId);
}
