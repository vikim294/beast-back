package com.vikim.beastback;

public record WsResponse(
        String type,
        String requestId,
        Object data
) {
}
