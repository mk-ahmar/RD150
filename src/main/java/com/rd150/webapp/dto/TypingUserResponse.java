package com.rd150.webapp.dto;

public record TypingUserResponse(
    Long userId,
    String username,
    String fullName
) {
}
