package com.vikim.beastback.gameroom;

import java.util.Set;

public record RoomSnapshot(
        String roomId,
        Set<RoomMember > players,
        Set<String> sessionIds
) {
}
