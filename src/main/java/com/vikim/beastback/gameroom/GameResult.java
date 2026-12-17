package com.vikim.beastback.gameroom;

public record GameResult(
        GameResultType type,
        Long loserId
) {
}
