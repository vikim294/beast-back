package com.vikim.beastback.player;

public record PlayerSnapshot(
    Long id,
    String sessionId,
    boolean online,
    int onlineVersion
) {
}
