package com.vikim.beastback.ws;

public record WsResponse(
        String type,
        String requestId,
        Object data
) {
}
