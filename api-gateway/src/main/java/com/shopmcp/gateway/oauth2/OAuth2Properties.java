package com.shopmcp.gateway.oauth2;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("shopmcp.gateway.oauth2")
public record OAuth2Properties(String issuer, Duration authorizationRequestTtl, Duration authorizationCodeTtl,
                               Duration authorizationRestartTtl, int maxStateLength, long maxPendingEntries,
                               List<RegisteredClient> clients) {

    public OAuth2Properties {
        clients = clients == null ? List.of() : List.copyOf(clients);
        authorizationRestartTtl = authorizationRestartTtl == null ? authorizationRequestTtl
                : authorizationRestartTtl;
        if (maxStateLength < 1) {
            throw new IllegalStateException("shopmcp.gateway.oauth2.max-state-length must be positive");
        }
        if (maxPendingEntries < 1) {
            throw new IllegalStateException("shopmcp.gateway.oauth2.max-pending-entries must be positive");
        }
    }

    public record RegisteredClient(String clientId, String name, List<String> redirectUris, SignInMethod signIn) {

        public RegisteredClient {
            redirectUris = redirectUris == null ? List.of() : List.copyOf(redirectUris);
            signIn = signIn == null ? SignInMethod.PAGE : signIn;
        }
    }
}
