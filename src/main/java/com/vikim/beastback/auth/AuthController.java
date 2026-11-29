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

import java.security.SecureRandom;

@RestController
@RequestMapping("/auth")
@Slf4j
@RequiredArgsConstructor
public class AuthController {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private final AuthService authService;
    private final JwtProperties properties;

    @Value("${app.cookie.secure}")
    boolean cookieSecure;

    private String generateCode() {
        int code = SECURE_RANDOM.nextInt(1_000_000);
        return String.format("%06d", code);
    }

    // 根据用户提供的手机号，发送验证码的接口
    @PostMapping("/verification-code")
    public ApiResponse<String> sendVerificationCode(
            @RequestParam("phoneNumber") String phoneNumber
    ){
        // todo 限流

        // 使用 SecureRandom 生成六位随机验证码
        String verificationCode = generateCode();

        // todo 存 redis


        // todo 构造短信文案

        // todo 第三方短信发送服务

        log.debug("verificationCode: {} for {}", verificationCode, phoneNumber);

        return ApiResponse.success("发送短信验证码成功", verificationCode);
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
