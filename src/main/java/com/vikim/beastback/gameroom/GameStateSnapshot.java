package com.vikim.beastback.gameroom;

public record GameStateSnapshot(
        boolean gameStarted,
        int version,
        Long currentPlayerId
) {
}
