package com.vikim.beastback.gameroom;

public record LeaveRoomResult(
        RoomSnapshot roomSnapshot,
        boolean gameStarted
) {
}
