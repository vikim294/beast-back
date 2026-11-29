package com.vikim.beastback.user;

import com.vikim.beastback.auth.AuthService;
import com.vikim.beastback.auth.LoginRequest;
import com.vikim.beastback.common.ApiResponse;
import com.vikim.beastback.common.UserAuthentication;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;

@RestController
@RequestMapping("/user")
@Slf4j
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    // 根据用户提供的手机号，发送验证码的接口
    @GetMapping
    public ApiResponse<UserResponse> sendVerificationCode(
        Authentication authentication
    ){
        Long userId = UserAuthentication.getUserId(authentication);

        return ApiResponse.success("获取用户成功", userService.getById(userId));
    }
}
