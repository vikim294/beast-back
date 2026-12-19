package com.vikim.beastback.player;

import com.vikim.beastback.user.Gender;

public record PlayerSnapshot(
    Long id,
    String sessionId,
    boolean online,
    int onlineVersion,
    String username,
    Gender gender
) {
}
