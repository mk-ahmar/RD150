package com.rd150.webapp.repository;

import com.rd150.webapp.model.GroupMember;
import com.rd150.webapp.model.GroupMemberRole;
import java.util.Collection;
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

    List<GroupMember> findByGroupIdAndUserIdIn(Long groupId, Collection<Long> userIds);

    List<GroupMember> findByGroupIdOrderByJoinedAtAscIdAsc(Long groupId);

    @Query("select m.group.id, count(m) from GroupMember m where m.group.id in :groupIds group by m.group.id")
    List<Object[]> countMembersByGroupIds(@Param("groupIds") List<Long> groupIds);

    long countByGroupId(Long groupId);

    long countByGroupIdAndRole(Long groupId, GroupMemberRole role);
}
