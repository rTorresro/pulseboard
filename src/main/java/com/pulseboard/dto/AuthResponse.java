package com.pulseboard.dto;

public record AuthResponse(
        String token,
        String tokenType,
        long expiresInMs,
        Long userId,
        String email,
        String name
) {
    public static AuthResponse bearer(String token, long expiresInMs, Long userId, String email, String name) {
        return new AuthResponse(token, "Bearer", expiresInMs, userId, email, name);
    }
}
