package com.vikim.beastback.user;

import java.time.Instant;

public record UserResponse(
        Long id,
        String phoneNumber,
        String username,
        Gender gender,
        Instant createdAt
) {
}
