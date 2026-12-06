package com.rd150.webapp.dto;

import com.rd150.webapp.model.UserAccount;
import java.time.Instant;

public record UserResponse(
    Long id,
    String firstName,
    String lastName,
    String fullName,
    String email,
    String username,
    Instant createdAt
) {
    public static UserResponse from(UserAccount user) {
        return new UserResponse(
            user.getId(),
            user.getFirstName(),
            user.getLastName(),
            user.getFullName(),
            user.getEmail(),
            user.getUsername(),
            user.getCreatedAt()
        );
    }
}
