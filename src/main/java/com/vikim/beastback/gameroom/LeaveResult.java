package com.vikim.beastback.gameroom;

import java.util.List;

public record LeaveResult(
        String roomId,
        List<String> remainingIds
) {
}
