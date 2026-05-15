package com.shopmcp.cart.config;

import com.shopmcp.cart.exception.GlobalExceptionHandler;
import com.shopmcp.cart.exception.ProblemDetailWriter;
import com.shopmcp.cart.web.CorrelationContextPropagation;
import com.shopmcp.cart.web.CorrelationIdFilter;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.codec.ServerCodecConfigurer;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ResilienceProperties.class)
public class WebSupportConfig {

    @Bean
    ProblemDetailWriter problemDetailWriter(ServerCodecConfigurer serverCodecConfigurer) {
        return new ProblemDetailWriter(serverCodecConfigurer);
    }

    @Bean
    GlobalExceptionHandler globalExceptionHandler(ProblemDetailWriter problemDetailWriter,
                                                  ResilienceProperties resilienceProperties) {
        return new GlobalExceptionHandler(problemDetailWriter, resilienceProperties);
    }

    @Bean
    CorrelationIdFilter correlationIdFilter() {
        return new CorrelationIdFilter();
    }

    @Bean
    CorrelationContextPropagation correlationContextPropagation() {
        return new CorrelationContextPropagation();
    }
}
