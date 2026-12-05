package com.vikim.beastback.gameroom;

import java.time.Instant;

public record RoomChatMsg(
        String id,
        Long speaker,
        String content,
        Instant sentAt
) {
}
