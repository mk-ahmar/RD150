package com.rd150.webapp.dto;

import com.rd150.webapp.model.GroupMember;
import java.time.Instant;

public record GroupMemberResponse(
    Long userId,
    String username,
    String firstName,
    String lastName,
    String fullName,
    String role,
    boolean creator,
    Instant joinedAt
) {
    public static GroupMemberResponse from(GroupMember member, Long creatorId) {
        return new GroupMemberResponse(
            member.getUser().getId(),
            member.getUser().getUsername(),
            member.getUser().getFirstName(),
            member.getUser().getLastName(),
            member.getUser().getFullName(),
            member.getRole().name(),
            member.getUser().getId().equals(creatorId),
            member.getJoinedAt()
        );
    }
}
