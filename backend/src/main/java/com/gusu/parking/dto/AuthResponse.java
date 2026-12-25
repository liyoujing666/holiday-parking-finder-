package com.gusu.parking.dto;

public record AuthResponse(String token, String tokenType, long expiresIn, UserVO user) {
    public static AuthResponse bearer(String token, long expiresIn, UserVO user) {
        return new AuthResponse(token, "Bearer", expiresIn, user);
    }
}
