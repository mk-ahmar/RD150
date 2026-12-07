package com.rd150.webapp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SendMessageRequest(
    @NotBlank(message = "Message cannot be empty.")
    @Size(max = 2000, message = "Message must be 2000 characters or fewer.")
    String content,
    Long replyToMessageId
) {
    public SendMessageRequest(String content) {
        this(content, null);
    }

    public SendMessageRequest {
        content = content == null ? null : content.trim();
    }
}
