package com.vikim.beastback.ws;

public record ConnectionResult(
        boolean exist,
        String previousSessionId,
        boolean previousOnline,
        int onlineVersion
) {
}
