package com.vikim.beastback.card;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record MoveCardMsg(
        @NotNull @Valid Position sourcePosition,
        @NotNull @Valid Position targetPosition
) {}