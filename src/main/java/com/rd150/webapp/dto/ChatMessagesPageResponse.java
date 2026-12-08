package com.rd150.webapp.dto;

import java.util.List;

public record ChatMessagesPageResponse(
    List<ChatMessageResponse> messages,
    Long deliveredUpToId,
    Long readUpToId,
    boolean hasMoreOlder,
    boolean peerTyping,
    String peerStatus
) {
}
