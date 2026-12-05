package com.vikim.beastback.gameroom;

import java.util.Set;

public record LeaveResult(
        String roomId,
        Set<Long> playerIds,
        Set<String> sessionIds
) {
}
