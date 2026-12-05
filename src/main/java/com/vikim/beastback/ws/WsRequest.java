package com.vikim.beastback.ws;

import tools.jackson.databind.JsonNode;

public record WsRequest(
        String type,
        String requestId,
        JsonNode data
) {
}
