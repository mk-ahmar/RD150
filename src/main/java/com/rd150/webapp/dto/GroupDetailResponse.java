package com.rd150.webapp.dto;

import java.time.Instant;
import java.util.List;

public record GroupDetailResponse(
    Long id,
    String name,
    Long createdById,
    boolean messagingAllowed,
    String myRole,
    int memberCount,
    Instant createdAt,
    List<GroupMemberResponse> members
) {
}
