package com.vikim.beastback.user;

import com.fasterxml.jackson.annotation.JsonCreator;

public enum Gender {
    FEMALE,
    MALE;

    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public static Gender fromJson(String value) {
        return Gender.valueOf(value);
    }
}
