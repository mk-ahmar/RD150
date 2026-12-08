package com.rd150.webapp.dto;

public record UserSearchResult(
    Long id,
    String username,
    String firstName,
    String lastName,
    String fullName,
    String relationshipStatus,
    Long requestId,
    String status
) {
}
