package com.vikim.beastback.user;

import org.hibernate.validator.constraints.CodePointLength;

public record UpdateUserRequest(
        @CodePointLength(max = 16, message = "用户名最多 16 个字符")
        String username,

        Gender gender
) {
}
