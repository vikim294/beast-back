package com.vikim.beastback.gameroom;

public class RoomException extends RuntimeException {
    private final String code;

    public RoomException(String code) {
        super(code);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
