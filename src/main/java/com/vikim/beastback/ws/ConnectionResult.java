package com.vikim.beastback.ws;

public record ConnectionResult(
        boolean exist,
        String previousSessionId,
        int onlineVersion
) {
}
