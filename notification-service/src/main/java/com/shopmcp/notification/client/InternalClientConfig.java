package com.shopmcp.notification.client;

import com.shopmcp.notification.config.ResilienceProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ResilienceProperties.class)
public class InternalClientConfig {

    @Bean
    InternalWebClientFactory internalWebClientFactory(ObjectProvider<WebClient.Builder> builder,
                                                      ResilienceProperties properties) {
        return new InternalWebClientFactory(builder.getIfAvailable(WebClient::builder), properties);
    }

    @Bean
    DownstreamGuard downstreamGuard(ResilienceProperties properties) {
        return new DownstreamGuard(properties);
    }
}
