package com.vikim.beastback.card;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import java.util.Objects;

public record Position(
        @Min(0)
        @Max(3)
        int x,

        @Min(0)
        @Max(3)
        int y
) {

    public boolean isSame(Position p) {
        return Objects.equals(x, p.x) && Objects.equals(y, p.y);
    }

    public boolean isAdjacent(Position p) {
        // 上
        if(Objects.equals(x, p.x) && Objects.equals(y - 1, p.y)) return true;

        // 下
        if(Objects.equals(x, p.x) && Objects.equals(y + 1, p.y)) return true;

        // 左
        if(Objects.equals(y, p.y) && Objects.equals(x - 1, p.x)) return true;

        // 右
        if(Objects.equals(y, p.y) && Objects.equals(x + 1, p.x)) return true;

        return false;
    }
}
