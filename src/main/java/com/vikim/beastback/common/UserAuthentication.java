package com.vikim.beastback.common;

import org.springframework.security.core.Authentication;

public class UserAuthentication {
    public static Long getUserId(Authentication authentication){
        return Long.valueOf(authentication.getName());
    }
}
