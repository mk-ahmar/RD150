package com.rd150.webapp.controller;

import com.rd150.webapp.config.AuthProperties;
import com.rd150.webapp.dto.ForgotPasswordRequest;
import com.rd150.webapp.dto.LoginRequest;
import com.rd150.webapp.dto.RegisterRequest;
import com.rd150.webapp.dto.ResetPasswordRequest;
import com.rd150.webapp.dto.UserResponse;
import com.rd150.webapp.service.AuthService;
import com.rd150.webapp.service.AuthService.AuthSessionResult;
import com.rd150.webapp.service.AuthService.PasswordResetChallenge;
import com.rd150.webapp.service.CurrentUserResolver;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class AuthController {

    private final AuthService authService;
    private final AuthProperties authProperties;
    private final CurrentUserResolver currentUserResolver;

    public AuthController(
        AuthService authService,
        AuthProperties authProperties,
        CurrentUserResolver currentUserResolver
    ) {
        this.authService = authService;
        this.authProperties = authProperties;
        this.currentUserResolver = currentUserResolver;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of("ok", true);
    }

    @PostMapping("/auth/register")
    public ResponseEntity<Map<String, Object>> register(
        @Valid @RequestBody RegisterRequest request,
        HttpServletRequest servletRequest
    ) {
        AuthSessionResult result = authService.register(request);
        ResponseCookie cookie = buildSessionCookie(servletRequest, result.rawToken(), result.ttl());
        return ResponseEntity
            .status(HttpStatus.CREATED)
            .header(HttpHeaders.SET_COOKIE, cookie.toString())
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .body(Map.of("user", result.user()));
    }

    @PostMapping("/auth/login")
    public ResponseEntity<Map<String, Object>> login(
        @Valid @RequestBody LoginRequest request,
        HttpServletRequest servletRequest
    ) {
        AuthSessionResult result = authService.login(request);
        ResponseCookie cookie = buildSessionCookie(servletRequest, result.rawToken(), result.ttl());
        return ResponseEntity
            .ok()
            .header(HttpHeaders.SET_COOKIE, cookie.toString())
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .body(Map.of("user", result.user()));
    }

    @PostMapping("/auth/logout")
    public ResponseEntity<Map<String, Object>> logout(HttpServletRequest servletRequest) {
        currentUserResolver.extractSessionToken(servletRequest).ifPresent(authService::logout);
        ResponseCookie cleared = buildClearedCookie(servletRequest);
        return ResponseEntity
            .ok()
            .header(HttpHeaders.SET_COOKIE, cleared.toString())
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .body(Map.of("ok", true));
    }

    @PostMapping("/auth/forgot-password")
    public ResponseEntity<Map<String, Object>> forgotPassword(
        @Valid @RequestBody ForgotPasswordRequest request
    ) {
        PasswordResetChallenge challenge = authService.requestPasswordReset(request);
        return ResponseEntity
            .ok()
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .body(Map.of(
                "resetToken", challenge.resetToken(),
                "email", challenge.email()
            ));
    }

    @PostMapping("/auth/reset-password")
    public ResponseEntity<Map<String, Object>> resetPassword(
        @Valid @RequestBody ResetPasswordRequest request
    ) {
        authService.completePasswordReset(request);
        return ResponseEntity
            .ok()
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .body(Map.of("ok", true));
    }

    @GetMapping("/auth/me")
    public ResponseEntity<Map<String, Object>> me(HttpServletRequest servletRequest) {
        Optional<UserResponse> user = currentUserResolver
            .resolveOptional(servletRequest)
            .map(UserResponse::from);

        if (user.isEmpty()) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("user", null);
            body.put("error", "Not authenticated");
            return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(body);
        }

        return ResponseEntity
            .ok()
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .body(Map.of("user", user.get()));
    }

    private ResponseCookie buildSessionCookie(
        HttpServletRequest request,
        String rawToken,
        Duration ttl
    ) {
        return ResponseCookie.from(authProperties.getCookieName(), rawToken)
            .httpOnly(true)
            .secure(isSecureRequest(request))
            .sameSite("Lax")
            .path("/")
            .maxAge(Math.max(0, ttl.toSeconds()))
            .build();
    }

    private ResponseCookie buildClearedCookie(HttpServletRequest request) {
        return ResponseCookie.from(authProperties.getCookieName(), "")
            .httpOnly(true)
            .secure(isSecureRequest(request))
            .sameSite("Lax")
            .path("/")
            .maxAge(0)
            .build();
    }

    private boolean isSecureRequest(HttpServletRequest request) {
        if (authProperties.isCookieSecure()) {
            return true;
        }
        String proto = request.getHeader("X-Forwarded-Proto");
        return "https".equalsIgnoreCase(proto);
    }
}
