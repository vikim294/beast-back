package com.vikim.beastback.common;

import org.springframework.security.core.Authentication;

import java.security.Principal;

public class UserAuthentication {
    public static Long getUserId(Authentication authentication){
        return Long.valueOf(authentication.getName());
    }

    public static Long getUserId(Principal principal){
        if(principal == null) {
            throw new BusinessException(ErrorCode.AUTHENTICATION_REQUIRED);
        }

        return Long.valueOf(principal.getName());
    }
}
