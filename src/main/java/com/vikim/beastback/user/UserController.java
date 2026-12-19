package com.vikim.beastback.user;

import com.vikim.beastback.common.ApiResponse;
import com.vikim.beastback.common.UserAuthentication;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping
    public ApiResponse<UserResponse> getUser(Authentication authentication) {
        Long userId = UserAuthentication.getUserId(authentication);

        return ApiResponse.success("获取用户成功", userService.getById(userId));
    }

    @PutMapping
    public ApiResponse<UserResponse> updateUser(
            Authentication authentication,
            @Valid @RequestBody UpdateUserRequest request
    ) {
        Long userId = UserAuthentication.getUserId(authentication);

        return ApiResponse.success("更新用户成功", userService.updateProfile(userId, request));
    }
}
