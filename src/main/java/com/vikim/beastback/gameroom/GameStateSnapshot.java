package com.vikim.beastback.gameroom;

import com.vikim.beastback.card.CardSnapshot;

public record GameStateSnapshot(
        boolean gameStarted,
        int version,
        Long currentPlayerId,
        CardSnapshot[][] gameTable
) {
}
