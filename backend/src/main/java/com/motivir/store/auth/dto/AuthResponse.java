package com.motivir.store.auth.dto;

import com.motivir.store.user.domain.User;
import com.motivir.store.user.dto.UserProfileResponse;

public record AuthResponse(
        String token,
        String tokenType,
        long expiresInSeconds,
        UserProfileResponse user
) {
    public static AuthResponse of(String token, long expiresInSeconds, User user) {
        return new AuthResponse(token, "Bearer", expiresInSeconds, UserProfileResponse.from(user));
    }
}
