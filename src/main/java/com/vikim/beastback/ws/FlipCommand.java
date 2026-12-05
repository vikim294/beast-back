package com.vikim.beastback.ws;

import jakarta.validation.constraints.*;

public record FlipCommand(
        @NotBlank
        String roomId,

        @NotNull
        @Min(0)
        @Max(15)
        Integer position
) {}
