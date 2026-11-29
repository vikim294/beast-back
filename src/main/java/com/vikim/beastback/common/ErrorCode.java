package com.vikim.beastback.common;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/*
    集中管理业务码、HTTP 状态码、响应消息
 */
@Getter
public enum ErrorCode {
    VALIDATION_FAILED(
            40000,
            HttpStatus.BAD_REQUEST,
            "请求参数校验失败"
    ),

    INVALID_VERIFICATION_CODE(
            40001,
            HttpStatus.BAD_REQUEST,
            "验证码无效"
    ),

    USER_NOT_FOUND(
            40004,
            HttpStatus.NOT_FOUND,
            "用户不存在"
    ),

    AUTHENTICATION_REQUIRED(
            40001,
            HttpStatus.UNAUTHORIZED,
            "未登录或访问令牌无效"
    ),

    ACCESS_DENIED(
            40003,
            HttpStatus.FORBIDDEN,
            "无权访问该资源"
    ),

    INTERNAL_ERROR(
            50000,
            HttpStatus.INTERNAL_SERVER_ERROR,
            "服务器内部错误"
    ),
    ;

    private final int code;
    private final HttpStatus httpStatus;
    private final String message;

    ErrorCode(int code, HttpStatus httpStatus, String message) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.message = message;
    }
}
