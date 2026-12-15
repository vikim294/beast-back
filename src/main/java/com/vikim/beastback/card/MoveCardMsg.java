package com.vikim.beastback.card;

public record MoveCardMsg(
        Position sourcePosition,
        Position targetPosition
) {
}
