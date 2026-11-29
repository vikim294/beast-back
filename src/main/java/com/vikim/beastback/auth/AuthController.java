package com.vikim.beastback.auth;

import com.vikim.beastback.common.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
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
            @RequestParam("phoneNumber") String phoneNumber
    ){
        authService.sendVerificationCode(phoneNumber);

        return ApiResponse.success("发送短信验证码成功");
    }

    // （注册并）登录
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<Void>> login(
            @Valid @RequestBody LoginRequest request
    ){
        String jwt = authService.login(request);

        // 把 JWT 放入 cookie
        ResponseCookie cookie = ResponseCookie
                .from("access_token", jwt)
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Lax")
                .path("/")
                .maxAge(properties.accessTokenTtl())
                .build();

        return ResponseEntity
                .ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(ApiResponse.success("登录成功"));
    }
}
