package com.rd150.webapp.dto;

import com.rd150.webapp.model.GroupMessage;
import java.time.Instant;

public record GroupMessageResponse(
    Long id,
    Long groupId,
    Long senderId,
    String senderUsername,
    String senderFullName,
    String senderRole,
    String content,
    ReplyPreviewResponse replyTo,
    Instant createdAt
) {
    public static GroupMessageResponse from(GroupMessage message, String senderRole) {
        return new GroupMessageResponse(
            message.getId(),
            message.getGroup().getId(),
            message.getSender().getId(),
            message.getSender().getUsername(),
            message.getSender().getFullName(),
            senderRole,
            message.getContent(),
            ReplyPreviewResponse.from(message.getReplyTo()),
            message.getCreatedAt()
        );
    }
}
