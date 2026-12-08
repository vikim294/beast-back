package com.vikim.beastback.ws;

import java.util.Set;

public record AbnormalDisconnectResult(
        Set<String> sessionIds,
        int onlineVersion
) {
}
