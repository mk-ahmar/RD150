package com.rd150.webapp.controller;

import com.rd150.webapp.dto.ChangePasswordRequest;
import com.rd150.webapp.dto.PresenceRequest;
import com.rd150.webapp.dto.SetUsernameRequest;
import com.rd150.webapp.dto.UpdateProfileRequest;
import com.rd150.webapp.dto.UserResponse;
import com.rd150.webapp.dto.UserSearchResult;
import com.rd150.webapp.model.PresenceStatus;
import com.rd150.webapp.model.UserAccount;
import com.rd150.webapp.service.AuthService;
import com.rd150.webapp.service.CurrentUserResolver;
import com.rd150.webapp.service.FriendService;
import com.rd150.webapp.service.PresenceService;
import com.rd150.webapp.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final CurrentUserResolver currentUserResolver;
    private final UserService userService;
    private final FriendService friendService;
    private final AuthService authService;
    private final PresenceService presenceService;

    public UserController(
        CurrentUserResolver currentUserResolver,
        UserService userService,
        FriendService friendService,
        AuthService authService,
        PresenceService presenceService
    ) {
        this.currentUserResolver = currentUserResolver;
        this.userService = userService;
        this.friendService = friendService;
        this.authService = authService;
        this.presenceService = presenceService;
    }

    @PostMapping("/username")
    public ResponseEntity<Map<String, Object>> setUsername(
        @Valid @RequestBody SetUsernameRequest request,
        HttpServletRequest servletRequest
    ) {
        UserAccount currentUser = currentUserResolver.requireAuthenticated(servletRequest);
        UserResponse updated = userService.setUsername(currentUser, request);
        return ResponseEntity
            .ok()
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .body(Map.of("user", updated));
    }

    @PutMapping("/profile")
    public ResponseEntity<Map<String, Object>> updateProfile(
        @Valid @RequestBody UpdateProfileRequest request,
        HttpServletRequest servletRequest
    ) {
        UserAccount currentUser = currentUserResolver.requireWithUsername(servletRequest);
        UserResponse updated = userService.updateProfile(currentUser, request);
        return ResponseEntity
            .ok()
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .body(Map.of("user", updated));
    }

    @PutMapping("/password")
    public ResponseEntity<Map<String, Object>> changePassword(
        @Valid @RequestBody ChangePasswordRequest request,
        HttpServletRequest servletRequest
    ) {
        UserAccount currentUser = currentUserResolver.requireAuthenticated(servletRequest);
        String currentToken = currentUserResolver.extractSessionToken(servletRequest).orElse(null);
        authService.changePassword(currentUser, currentToken, request);
        return ResponseEntity
            .ok()
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .body(Map.of("ok", true));
    }

    @GetMapping("/search")
    public ResponseEntity<Map<String, Object>> searchUsers(
        @RequestParam(name = "q", defaultValue = "") String query,
        HttpServletRequest servletRequest
    ) {
        UserAccount currentUser = currentUserResolver.requireWithUsername(servletRequest);
        List<UserSearchResult> results = friendService.searchUsers(currentUser, query);
        return ResponseEntity
            .ok()
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .body(Map.of("users", results));
    }

    @PostMapping("/presence")
    public ResponseEntity<Map<String, Object>> updatePresence(
        @Valid @RequestBody PresenceRequest request,
        HttpServletRequest servletRequest
    ) {
        UserAccount currentUser = currentUserResolver.requireAuthenticated(servletRequest);
        boolean active = Boolean.TRUE.equals(request.active());
        if (active) {
            presenceService.markOnline(currentUser.getId());
        } else {
            presenceService.markAway(currentUser.getId());
        }
        PresenceStatus status = active ? PresenceStatus.ONLINE : PresenceStatus.AWAY;
        return ResponseEntity
            .ok()
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .body(Map.of("status", status.name()));
    }
}
