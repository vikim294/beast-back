package com.vikim.beastback.gameroom;

public record LeaveRoomResult(
        RoomSnapshot room,
        boolean gameStarted
) {
}
