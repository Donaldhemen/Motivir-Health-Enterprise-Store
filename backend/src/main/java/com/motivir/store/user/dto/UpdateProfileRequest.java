package com.motivir.store.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @NotBlank(message = "Name is required")
        @Size(max = 255, message = "Name must be at most 255 characters")
        String name,

        @Pattern(
                regexp = "^(?:0\\d{10}|\\+234\\d{10})$",
                message = "Phone must be a valid Nigerian number (0XXXXXXXXXX or +234XXXXXXXXXX)")
        String phone
) {}
