package com.vikim.beastback.gameroom;

import com.vikim.beastback.user.Gender;

public record RoomMember(
        Long id,
        boolean online,
        int onlineVersion,
        boolean prepared,
        String username,
        Gender gender
) {
}
