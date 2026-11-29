package com.vikim.beastback.common;

public record ApiResponse<T>(
        int code,
        String message,
        T data
) {
    public static <T>ApiResponse<T> failure(
            int code,
            String message
    ){
        return new ApiResponse<>(code, message, null);
    }

    public static <T>ApiResponse<T> success(
            String message,
            T data
    ){
        return new ApiResponse<>(0, message, data);
    }

    public static ApiResponse<Void> success(
            String message
    ){
        return new ApiResponse<>(0, message, null);
    }
}
