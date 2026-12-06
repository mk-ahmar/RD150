package com.rd150.webapp.service;

import com.rd150.webapp.dto.SetUsernameRequest;
import com.rd150.webapp.dto.UpdateProfileRequest;
import com.rd150.webapp.dto.UserResponse;
import com.rd150.webapp.model.UserAccount;
import com.rd150.webapp.repository.UserAccountRepository;
import java.util.Map;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserAccountRepository userRepository;

    public UserService(UserAccountRepository userRepository) {
        this.userRepository = userRepository;
    }

    /**
     * Assign or update the authenticated user's unique lowercase username.
     */
    @Transactional
    public UserResponse setUsername(UserAccount currentUser, SetUsernameRequest request) {
        String desired = request.username();
        if (desired.equals(currentUser.getUsername())) {
            return UserResponse.from(currentUser);
        }

        ensureUsernameAvailable(desired, currentUser.getId());
        currentUser.setUsername(desired);
        return saveProfileChanges(currentUser);
    }

    /**
     * Update the authenticated user's name, unique username, and unique email ID.
     */
    @Transactional
    public UserResponse updateProfile(UserAccount currentUser, UpdateProfileRequest request) {
        if (!request.username().equals(currentUser.getUsername())) {
            ensureUsernameAvailable(request.username(), currentUser.getId());
        }
        if (!request.email().equals(currentUser.getEmail())) {
            ensureEmailAvailable(request.email(), currentUser.getId());
        }

        currentUser.setFirstName(request.firstName());
        currentUser.setLastName(request.lastName());
        currentUser.setUsername(request.username());
        currentUser.setEmail(request.email());

        return saveProfileChanges(currentUser);
    }

    private void ensureUsernameAvailable(String desiredUsername, Long currentUserId) {
        Optional<UserAccount> existing = userRepository.findByUsernameIgnoreCase(desiredUsername);
        if (existing.isPresent() && !existing.get().getId().equals(currentUserId)) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "That username is already taken. Choose another.",
                Map.of("username", "That username is already taken.")
            );
        }
    }

    private void ensureEmailAvailable(String desiredEmail, Long currentUserId) {
        Optional<UserAccount> existing = userRepository.findByEmailIgnoreCase(desiredEmail);
        if (existing.isPresent() && !existing.get().getId().equals(currentUserId)) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "An account with this email already exists.",
                Map.of("email", "An account with this email already exists.")
            );
        }
    }

    private UserResponse saveProfileChanges(UserAccount user) {
        try {
            return UserResponse.from(userRepository.saveAndFlush(user));
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "That username or email is already in use.",
                Map.of()
            );
        }
    }
}
