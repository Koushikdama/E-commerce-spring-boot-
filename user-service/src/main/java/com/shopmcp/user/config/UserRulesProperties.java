package com.shopmcp.user.config;

import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("shopmcp.rules")
public record UserRulesProperties(@Positive int maxAddressesPerUser, @Positive int customRoleLimit,
                                  @Positive int claimsSyncConcurrency) {
}
