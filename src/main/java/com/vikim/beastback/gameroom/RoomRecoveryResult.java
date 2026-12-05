package com.vikim.beastback.gameroom;

import java.util.Set;

public record RoomRecoveryResult(
        String roomId,
        Set<Long> memberIds
) {
}
