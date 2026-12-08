package com.rd150.webapp.dto;

import java.util.List;

public record GroupMessagesPageResponse(
    List<GroupMessageResponse> messages,
    boolean messagingAllowed,
    String myRole,
    int memberCount,
    boolean hasMoreOlder,
    List<TypingUserResponse> typingUsers
) {
}
