package com.vikim.beastback.auth;

import com.vikim.beastback.common.BusinessException;
import com.vikim.beastback.common.ErrorCode;
import com.vikim.beastback.player.PlayerService;
import com.vikim.beastback.ws.WsSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.security.SecureRandom;
import java.util.Optional;

@Slf4j
@RequiredArgsConstructor
@Service
public class AuthService {

    private final AuthMapper authMapper;
    private final JwtService jwtService;
    private final VerificationCodeService verificationCodeService;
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

    public String login(LoginRequest request){
        // 原子 校验手机号 + 验证码，然后删除 redis
        verificationCodeService.checkLoginCode(request.phoneNumber(), request.verificationCode());

        // 校验手机号是否已注册
        Optional<Long> optionalUserId = authMapper.findByPhoneNumber(request.phoneNumber());

        // 已注册则直接登录
        if(optionalUserId.isPresent()) {
            // 签发 jwt 并返回
            return jwtService.generateAccessToken(optionalUserId.get());
        }
        else {
            // 未注册则注册
            RegisterAccountMapperParam param = new RegisterAccountMapperParam();
            param.setPhoneNumber(request.phoneNumber());

            // 注册
            if(authMapper.registerAccount(param) != 1) {
                throw new BusinessException(ErrorCode.INTERNAL_ERROR);
            }

            // 然后登录
            // 签发 jwt 并返回
            return jwtService.generateAccessToken(param.getId());
        }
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
