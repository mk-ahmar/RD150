package com.rd150.webapp.dto;

import jakarta.validation.constraints.NotBlank;

public record SendChatRequestDto(
    @NotBlank(message = "Target username is required.")
    String username
) {
    public SendChatRequestDto {
        username = InputNormalization.normalizeUsername(username);
    }
}
