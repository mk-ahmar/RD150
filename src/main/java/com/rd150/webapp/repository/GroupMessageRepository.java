package com.rd150.webapp.repository;

import com.rd150.webapp.model.GroupMessage;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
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
        order by m.id desc
        """)
    List<GroupMessage> findLatestByGroupId(@Param("groupId") Long groupId, Pageable pageable);

    @Query("""
        select m from GroupMessage m
        join fetch m.sender
        left join fetch m.replyTo rt
        left join fetch rt.sender
        where m.group.id = :groupId and m.id < :beforeId
        order by m.id desc
        """)
    List<GroupMessage> findOlderByGroupId(
        @Param("groupId") Long groupId,
        @Param("beforeId") Long beforeId,
        Pageable pageable
    );

    @Query("""
        select m from GroupMessage m
        join fetch m.sender
        left join fetch m.replyTo rt
        left join fetch rt.sender
        where m.group.id = :groupId and m.id > :afterId
        order by m.id asc
        """)
    List<GroupMessage> findNewerByGroupId(
        @Param("groupId") Long groupId,
        @Param("afterId") Long afterId,
        Pageable pageable
    );

    @Query("""
        select m from GroupMessage m
        join fetch m.sender
        where m.id in (
            select max(m2.id) from GroupMessage m2
            where m2.group.id in :groupIds
            group by m2.group.id
        )
        """)
    List<GroupMessage> findLatestForGroups(@Param("groupIds") List<Long> groupIds);

    Optional<GroupMessage> findTopByGroupIdOrderByIdDesc(Long groupId);
}
