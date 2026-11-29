package com.vikim.beastback.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record LoginRequest(
        @NotBlank(message = "手机号不能为空")
        @Pattern(
                regexp = "1[3-9][0-9]{9}",
                message = "手机号格式不正确"
        )
        String phoneNumber,

        @NotBlank(message = "验证码不能为空")
        @Pattern(
                regexp = "[0-9]{6}",
                message = "验证码必须是6位数字"
        )
        String verificationCode
) {
}