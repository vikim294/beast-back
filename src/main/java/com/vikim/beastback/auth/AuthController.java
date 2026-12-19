package com.vikim.beastback.auth;

import com.vikim.beastback.common.ApiResponse;
import com.vikim.beastback.common.UserAuthentication;
import com.vikim.beastback.user.UserResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
@Slf4j
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final JwtProperties properties;

    @Value("${app.cookie.secure}")
    boolean cookieSecure;

    // 根据用户提供的手机号，发送验证码的接口
    @PostMapping("/verification-code")
    public ApiResponse<Void> sendVerificationCode(

            // todo 错误信息没展示，都是"请求参数校验失败"
            @NotBlank(message = "手机号不能为空")
            @Pattern(
                    regexp = "1[3-9][0-9]{9}",
                    message = "手机号格式不正确"
            )
            @RequestParam("phoneNumber")
            String phoneNumber
    ){
        authService.sendVerificationCode(phoneNumber);

        return ApiResponse.success("发送短信验证码成功");
    }

    // （注册并）登录
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<UserResponse>> login(
            @Valid @RequestBody LoginRequest request
    ){
        AuthService.LoginResult result = authService.login(request);

        // 把 JWT 放入 cookie
        ResponseCookie cookie = ResponseCookie
                .from("access_token", result.accessToken())
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Lax")
                .path("/")
                .maxAge(properties.accessTokenTtl())
                .build();

        return ResponseEntity
                .ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(ApiResponse.success("登录成功", result.user()));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            Authentication authentication
    ){
        authService.logout(UserAuthentication.getUserId(authentication));

        ResponseCookie cookie = ResponseCookie
                .from("access_token", "")
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Lax")
                .path("/")
                .maxAge(0)
                .build();

        return ResponseEntity
                .ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(ApiResponse.success("退出登录成功"));
    }
}
