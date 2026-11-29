package com.vikim.beastback.auth;

import com.vikim.beastback.common.BusinessException;
import com.vikim.beastback.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

@Component
@RequiredArgsConstructor
public class VerificationCodeService {

    private final StringRedisTemplate stringRedisTemplate;

    private static final DefaultRedisScript<Long> LOGIN_VERIFY_SCRIPT = new DefaultRedisScript<>(
            """
                    local code = redis.call('GET', KEYS[1])
                    
                    if not code or code ~= ARGV[1] then
                        return 0
                    end
                    
                    redis.call('DEL', KEYS[1])
                    
                    return 1
                    """,
            Long.class
    );

    private String getLoginKey(String phoneNumber) {
        return "login:verification-code:" + phoneNumber;
    }

    public void setLoginCode(String phoneNumber, String code){
        stringRedisTemplate.opsForValue()
                .set(getLoginKey(phoneNumber), code, Duration.ofMinutes(3));
    }

    public void checkLoginCode(String phoneNumber, String code) {
        Long res = stringRedisTemplate.execute(LOGIN_VERIFY_SCRIPT, List.of(getLoginKey(phoneNumber)), code);

        if (!Long.valueOf(1L).equals(res)) {
            throw new BusinessException(ErrorCode.INVALID_VERIFICATION_CODE);
        }
    }
}
