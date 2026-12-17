package com.vikim.beastback.gameroom;

public record RoomState(
        RoomSnapshot roomSnapshot,
        GameStateSnapshot gameStateSnapshot,
        GameResult gameResult
) {
}
