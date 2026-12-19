package com.vikim.beastback.auth;

import com.vikim.beastback.common.BusinessException;
import com.vikim.beastback.common.ErrorCode;
import com.vikim.beastback.player.PlayerService;
import com.vikim.beastback.user.UserResponse;
import com.vikim.beastback.user.UserService;
import com.vikim.beastback.ws.WsSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.security.SecureRandom;

@Slf4j
@RequiredArgsConstructor
@Service
public class AuthService {

    private final AuthMapper authMapper;
    private final JwtService jwtService;
    private final VerificationCodeService verificationCodeService;
    private final UserService userService;
    private final PlayerService playerService;
    private final WsSession wsSession;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private String generateCode() {
        int code = SECURE_RANDOM.nextInt(1_000_000);
        return String.format("%06d", code);
    }

    public void sendVerificationCode(String phoneNumber){
        // todo 限流

        // 使用 SecureRandom 生成六位随机验证码
        String verificationCode = generateCode();

        // 存 redis
        verificationCodeService.setLoginCode(phoneNumber, verificationCode);

        // 构造短信文案
        String content = "验证码: " + verificationCode + "，3 分钟内有效";

        // todo 第三方短信发送服务

        log.info("verificationCode: {} for {}", verificationCode, phoneNumber);
    }

    public LoginResult login(LoginRequest request) {
        // 原子 校验手机号 + 验证码，然后删除 redis
        verificationCodeService.checkLoginCode(request.phoneNumber(), request.verificationCode());

        Long userId = authMapper.findByPhoneNumber(request.phoneNumber())
                .orElseGet(() -> registerAccount(request.phoneNumber()));
        UserResponse user = userService.getById(userId);
        return new LoginResult(jwtService.generateAccessToken(userId), user);
    }

    private Long registerAccount(String phoneNumber) {
        RegisterAccountMapperParam param = new RegisterAccountMapperParam();
        param.setPhoneNumber(phoneNumber);

        if (authMapper.registerAccount(param) != 1) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }

        return param.getId();
    }

    record LoginResult(String accessToken, UserResponse user) {
    }

    public void logout(Long userId) {
        // 找到用户的 sessionId
        String sessionId = playerService.getPlayerSessionId(userId);

        try {
            // close session
            wsSession.logSessionOut(sessionId);
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.LOGOUT_ERROR);
        }
    }
}
