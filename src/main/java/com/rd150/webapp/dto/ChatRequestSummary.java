package com.rd150.webapp.dto;

import java.time.Instant;

public record ChatRequestSummary(
    Long id,
    String status,
    String direction,
    PublicUserSummary user,
    Instant createdAt,
    Instant respondedAt
) {
}
