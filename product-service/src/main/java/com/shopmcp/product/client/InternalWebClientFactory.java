package com.shopmcp.product.client;

import com.shopmcp.product.config.ResilienceProperties;
import com.shopmcp.product.security.CurrentUser;
import com.shopmcp.product.security.CurrentUserResolver;
import com.shopmcp.product.security.GatewayHeaders;
import com.shopmcp.product.web.CorrelationId;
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
    private final ResilienceProperties properties;

    public InternalWebClientFactory(WebClient.Builder builder, ResilienceProperties properties) {
        this.builder = builder;
        this.properties = properties;
    }

    public WebClient create(String baseUrl) {
        return create(baseUrl, properties.responseTimeout());
    }

    public WebClient create(String baseUrl, Duration responseTimeout) {
        HttpClient httpClient = HttpClient.create()
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, (int) properties.connectTimeout().toMillis())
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
                    .ifPresent(userId -> withCorrelation.header(GatewayHeaders.USER_ID, userId));
            return next.exchange(withCorrelation.build());
        });
    }
}
