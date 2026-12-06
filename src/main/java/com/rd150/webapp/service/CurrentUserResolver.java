package com.rd150.webapp.service;

import com.rd150.webapp.config.AuthProperties;
import com.rd150.webapp.model.UserAccount;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class CurrentUserResolver {

    private final AuthService authService;
    private final AuthProperties authProperties;

    public CurrentUserResolver(AuthService authService, AuthProperties authProperties) {
        this.authService = authService;
        this.authProperties = authProperties;
    }

    public Optional<String> extractSessionToken(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        String cookieName = authProperties.getCookieName();
        for (Cookie cookie : cookies) {
            if (cookieName.equals(cookie.getName())) {
                return Optional.ofNullable(cookie.getValue());
            }
        }
        return Optional.empty();
    }

    public Optional<UserAccount> resolveOptional(HttpServletRequest request) {
        return extractSessionToken(request).flatMap(authService::findAuthenticatedAccount);
    }

    public UserAccount requireAuthenticated(HttpServletRequest request) {
        return resolveOptional(request)
            .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Not authenticated"));
    }

    public UserAccount requireWithUsername(HttpServletRequest request) {
        UserAccount user = requireAuthenticated(request);
        if (user.getUsername() == null || user.getUsername().isBlank()) {
            throw new ApiException(
                HttpStatus.FORBIDDEN,
                "Please set your unique username first."
            );
        }
        return user;
    }
}
