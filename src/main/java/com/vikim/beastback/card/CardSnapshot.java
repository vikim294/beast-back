package com.vikim.beastback.card;

public record CardSnapshot(
     CardRole role,
     boolean revealed,
     boolean killed,
     Long playerId
) {
}
