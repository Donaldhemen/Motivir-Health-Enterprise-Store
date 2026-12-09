package com.motivir.store.user.dto;

import com.motivir.store.user.domain.Role;
import com.motivir.store.user.domain.User;
import java.time.Instant;

public record UserProfileResponse(
        Long id,
        String name,
        String email,
        String phone,
        Role role,
        Instant createdAt
) {
    public static UserProfileResponse from(User user) {
        return new UserProfileResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getPhone(),
                user.getRole(),
                user.getCreatedAt());
    }
}
