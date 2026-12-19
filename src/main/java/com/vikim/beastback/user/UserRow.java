package com.vikim.beastback.user;

import java.time.LocalDateTime;

public record UserRow(
        Long id,
        String phoneNumber,
        String username,
        Gender gender,
        LocalDateTime createdAt
) {
}
