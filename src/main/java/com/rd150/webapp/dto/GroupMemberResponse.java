package com.rd150.webapp.dto;

import com.rd150.webapp.model.GroupMember;
import com.rd150.webapp.model.PresenceStatus;
import java.time.Instant;

public record GroupMemberResponse(
    Long userId,
    String username,
    String firstName,
    String lastName,
    String fullName,
    String role,
    boolean creator,
    Instant joinedAt,
    String status
) {
    public static GroupMemberResponse from(
        GroupMember member,
        Long creatorId,
        PresenceStatus status
    ) {
        return new GroupMemberResponse(
            member.getUser().getId(),
            member.getUser().getUsername(),
            member.getUser().getFirstName(),
            member.getUser().getLastName(),
            member.getUser().getFullName(),
            member.getRole().name(),
            member.getUser().getId().equals(creatorId),
            member.getJoinedAt(),
            (status != null ? status : PresenceStatus.OFFLINE).name()
        );
    }
}
