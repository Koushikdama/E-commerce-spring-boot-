package com.shopmcp.notification.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class SecuritySupportConfig {

    @Bean
    CurrentUserResolver currentUserResolver() {
        return new CurrentUserResolver();
    }

    @Bean
    GatewayUserFilter gatewayUserFilter() {
        return new GatewayUserFilter();
    }
}
