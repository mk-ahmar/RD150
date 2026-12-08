package com.rd150.webapp.dto;

import java.time.Instant;

public record FriendSummary(
    Long requestId,
    PublicUserSummary friend,
    String lastMessage,
    Long lastMessageSenderId,
    String lastMessageStatus,
    Instant lastMessageAt,
    Instant connectedAt,
    boolean peerTyping
) {
}
