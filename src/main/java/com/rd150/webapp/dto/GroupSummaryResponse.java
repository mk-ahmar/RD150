package com.rd150.webapp.dto;

import java.time.Instant;
import java.util.List;

public record GroupSummaryResponse(
    Long id,
    String name,
    Long createdById,
    boolean messagingAllowed,
    String myRole,
    int memberCount,
    String lastMessage,
    Long lastMessageSenderId,
    String lastMessageSenderUsername,
    String lastMessageSenderFullName,
    Instant lastMessageAt,
    Instant createdAt,
    List<TypingUserResponse> typingUsers
) {
}
