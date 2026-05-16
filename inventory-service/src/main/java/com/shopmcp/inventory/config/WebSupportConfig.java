package com.shopmcp.inventory.config;

import com.shopmcp.inventory.exception.GlobalExceptionHandler;
import com.shopmcp.inventory.exception.ProblemDetailWriter;
import com.shopmcp.inventory.web.CorrelationContextPropagation;
import com.shopmcp.inventory.web.CorrelationIdFilter;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.codec.ServerCodecConfigurer;
import tools.jackson.databind.cfg.CoercionAction;
import tools.jackson.databind.cfg.CoercionInputShape;
import tools.jackson.databind.type.LogicalType;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({ResilienceProperties.class, PagingProperties.class})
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

    @Bean
    JsonMapperBuilderCustomizer blankEnumsAsNull() {
        return builder -> builder.withCoercionConfig(LogicalType.Enum,
                config -> config.setCoercion(CoercionInputShape.EmptyString, CoercionAction.AsNull));
    }
}
