package com.rd150.webapp.dto;

import com.rd150.webapp.model.ChatMessage;
import java.time.Instant;

public record ChatMessageResponse(
    Long id,
    Long senderId,
    String senderUsername,
    String senderFullName,
    String content,
    ReplyPreviewResponse replyTo,
    String status,
    Instant deliveredAt,
    Instant readAt,
    Instant createdAt
) {
    public static ChatMessageResponse from(ChatMessage message) {
        return new ChatMessageResponse(
            message.getId(),
            message.getSender().getId(),
            message.getSender().getUsername(),
            message.getSender().getFullName(),
            message.getContent(),
            ReplyPreviewResponse.from(message.getReplyTo()),
            message.getReceiptStatus().name(),
            message.getDeliveredAt(),
            message.getReadAt(),
            message.getCreatedAt()
        );
    }
}
