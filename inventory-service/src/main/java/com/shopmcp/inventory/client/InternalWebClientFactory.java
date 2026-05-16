package com.shopmcp.inventory.client;

import com.shopmcp.inventory.config.ResilienceProperties;
import com.shopmcp.inventory.security.CurrentUser;
import com.shopmcp.inventory.security.CurrentUserResolver;
import com.shopmcp.inventory.security.InternalHeaders;
import com.shopmcp.inventory.web.CorrelationId;
import io.netty.channel.ChannelOption;
import java.time.Duration;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.ClientRequest;
import org.springframework.web.reactive.function.client.ExchangeFilterFunction;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.netty.http.client.HttpClient;

public class InternalWebClientFactory {

    private final WebClient.Builder builder;
    private final int connectTimeoutMillis;
    private final Duration responseTimeout;

    public InternalWebClientFactory(WebClient.Builder builder, ResilienceProperties properties) {
        this.builder = builder;
        this.connectTimeoutMillis = Math.toIntExact(properties.connectTimeout().toMillis());
        this.responseTimeout = properties.responseTimeout();
    }

    public WebClient create(String baseUrl) {
        return create(baseUrl, responseTimeout);
    }

    public WebClient create(String baseUrl, Duration responseTimeout) {
        HttpClient httpClient = HttpClient.create()
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, connectTimeoutMillis)
                .responseTimeout(responseTimeout);
        return builder.clone()
                .baseUrl(baseUrl)
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .filter(propagateContext())
                .build();
    }

    static ExchangeFilterFunction propagateContext() {
        return (request, next) -> Mono.deferContextual(context -> {
            ClientRequest.Builder withCorrelation = ClientRequest.from(request);
            CorrelationId.from(context).ifPresent(id -> withCorrelation.header(CorrelationId.HEADER, id));
            CurrentUserResolver.from(context).map(CurrentUser::userId)
                    .ifPresent(userId -> withCorrelation.header(InternalHeaders.USER_ID, userId));
            return next.exchange(withCorrelation.build());
        });
    }
}
