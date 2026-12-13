package com.vikim.beastback.gameroom;

import java.util.List;
import java.util.Set;

public record RoomSnapshot(
        String roomId,
        List<RoomMember> members,
        Set<String> sessionIds
) {
}
