package com.shopmcp.product.config;

import com.shopmcp.product.exception.GlobalExceptionHandler;
import com.shopmcp.product.exception.ProblemDetailWriter;
import com.shopmcp.product.web.CorrelationContextPropagation;
import com.shopmcp.product.web.CorrelationIdFilter;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.codec.ServerCodecConfigurer;
import tools.jackson.databind.cfg.CoercionAction;
import tools.jackson.databind.cfg.CoercionInputShape;
import tools.jackson.databind.type.LogicalType;

@Configuration(proxyBeanMethods = false)
public class WebSupportConfig {

    @Bean
    ProblemDetailWriter problemDetailWriter(ServerCodecConfigurer serverCodecConfigurer) {
        return new ProblemDetailWriter(serverCodecConfigurer);
    }

    @Bean
    GlobalExceptionHandler globalExceptionHandler(ProblemDetailWriter problemDetailWriter) {
        return new GlobalExceptionHandler(problemDetailWriter);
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
