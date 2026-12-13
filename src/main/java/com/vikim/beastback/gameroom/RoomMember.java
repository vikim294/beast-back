package com.vikim.beastback.gameroom;

public record RoomMember(
        Long id,
        boolean online,
        int onlineVersion,
        boolean prepared
) {
}
