package com.rd150.webapp.repository;

import com.rd150.webapp.model.GroupMember;
import com.rd150.webapp.model.GroupMemberRole;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GroupMemberRepository extends JpaRepository<GroupMember, Long> {

    @Query("""
        select m from GroupMember m
        join fetch m.group g
        join fetch g.createdBy
        where m.user.id = :userId
        """)
    List<GroupMember> findAllByUserIdWithGroup(@Param("userId") Long userId);

    Optional<GroupMember> findByGroupIdAndUserId(Long groupId, Long userId);

    List<GroupMember> findByGroupIdOrderByJoinedAtAscIdAsc(Long groupId);

    long countByGroupId(Long groupId);

    long countByGroupIdAndRole(Long groupId, GroupMemberRole role);
}
