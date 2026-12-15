package com.vikim.beastback.card;

import lombok.Getter;

public enum CardRole {

    Elephant(1, "象"),
    Lion(2, "狮"),
    Tiger(3, "虎"),
    Leopard(4, "豹"),
    Wolf(5, "狼"),
    Dog(6, "狗"),
    Cat(7, "猫"),
    Rat(8, "鼠");

    @Getter
    private final int code;

    @Getter
    private final String label;

    CardRole(int code, String label) {
        this.code = code;
        this.label = label;
    }
}

