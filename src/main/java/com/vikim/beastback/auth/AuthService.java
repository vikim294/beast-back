package com.vikim.beastback.auth;

import com.vikim.beastback.common.BusinessException;
import com.vikim.beastback.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Slf4j
@RequiredArgsConstructor
@Service
public class AuthService {

    private final AuthMapper authMapper;
    private final JwtService jwtService;

    public String login(LoginRequest request){
        // todo 原子 校验手机号 + 验证码，然后删除 redis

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
}
