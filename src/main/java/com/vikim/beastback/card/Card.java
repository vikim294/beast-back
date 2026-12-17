package com.vikim.beastback.card;

import lombok.Getter;

public class Card {

    private CardRole role;

    @Getter
    private boolean revealed;

    @Getter
    private boolean killed;

    @Getter
    private Long playerId;

    public Card(
            CardRole role,
            Long playerId
    ){
        this.role = role;
        this.revealed = false;
        this.killed = false;
        this.playerId = playerId;
    }

    public CardSnapshot snapshot() {
        return new CardSnapshot(
                role,
                revealed,
                killed,
                playerId
        );
    }

    public CardSnapshot getCover() {
        return new CardSnapshot(
                null,
                false,
                false,
                null
        );
    }

    public void reveal(){
        revealed = true;
    }

    public void markKilled(){
        killed = true;
    }
}
