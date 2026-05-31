package com.pulseboard.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.springframework.http.HttpStatus.UNAUTHORIZED;

public final class SecurityUtils {

    private SecurityUtils() {}

    public static Optional<UserPrincipal> currentPrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return Optional.empty();
        }
        Object principal = auth.getPrincipal();
        return principal instanceof UserPrincipal up ? Optional.of(up) : Optional.empty();
    }

    public static Optional<Long> currentUserId() {
        return currentPrincipal().map(UserPrincipal::userId);
    }

    public static Long requireCurrentUserId() {
        return currentUserId()
                .orElseThrow(() -> new ResponseStatusException(UNAUTHORIZED, "Not authenticated"));
    }
}
