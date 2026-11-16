package com.vikim.beastback.gameroom;

import java.util.List;

public record RoomSnapshot(
        String roomId,
        List<String> memberIds
) {
}
