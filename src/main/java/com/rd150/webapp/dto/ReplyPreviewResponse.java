package com.rd150.webapp.dto;

import com.rd150.webapp.model.ChatMessage;
import com.rd150.webapp.model.GroupMessage;

public record ReplyPreviewResponse(
    Long id,
    Long senderId,
    String senderUsername,
    String senderFullName,
    String content
) {
    public static ReplyPreviewResponse from(ChatMessage replyTo) {
        if (replyTo == null) {
            return null;
        }
        return new ReplyPreviewResponse(
            replyTo.getId(),
            replyTo.getSender().getId(),
            replyTo.getSender().getUsername(),
            replyTo.getSender().getFullName(),
            replyTo.getContent()
        );
    }

    public static ReplyPreviewResponse from(GroupMessage replyTo) {
        if (replyTo == null) {
            return null;
        }
        return new ReplyPreviewResponse(
            replyTo.getId(),
            replyTo.getSender().getId(),
            replyTo.getSender().getUsername(),
            replyTo.getSender().getFullName(),
            replyTo.getContent()
        );
    }
}
