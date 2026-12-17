package com.vikim.beastback.gameroom;

public record GameOverMsg(
        RoomSnapshot roomSnapshot,
        GameResult gameResult
) {
}
