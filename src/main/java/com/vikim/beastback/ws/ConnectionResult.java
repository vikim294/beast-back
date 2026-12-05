package com.vikim.beastback.ws;

public record ConnectionResult(
        boolean exist,
        boolean previousOnline
) {
}
