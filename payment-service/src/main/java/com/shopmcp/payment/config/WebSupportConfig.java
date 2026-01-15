package com.shopmcp.payment.config;

import com.shopmcp.payment.exception.GlobalExceptionHandler;
import com.shopmcp.payment.exception.ProblemDetailWriter;
import com.shopmcp.payment.web.CorrelationContextPropagation;
import com.shopmcp.payment.web.CorrelationIdFilter;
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
