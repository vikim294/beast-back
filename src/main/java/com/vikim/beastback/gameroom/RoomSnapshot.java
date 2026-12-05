package com.vikim.beastback.gameroom;

import java.util.List;
import java.util.Set;

public record RoomSnapshot(
        String roomId,
        Set<Long> playerIds,
        Set<String> sessionIds,
        List<RoomChatMsg> chatMsgList
) {
}
