package com.shopmcp.user.config;

import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("shopmcp.password")
public record PasswordProperties(@Positive int minLength, @Positive int maxLength) {
}
