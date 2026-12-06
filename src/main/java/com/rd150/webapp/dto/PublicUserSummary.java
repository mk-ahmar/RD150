package com.rd150.webapp.dto;

import com.rd150.webapp.model.UserAccount;

public record PublicUserSummary(
    Long id,
    String username,
    String firstName,
    String lastName,
    String fullName
) {
    public static PublicUserSummary from(UserAccount user) {
        return new PublicUserSummary(
            user.getId(),
            user.getUsername(),
            user.getFirstName(),
            user.getLastName(),
            user.getFullName()
        );
    }
}
