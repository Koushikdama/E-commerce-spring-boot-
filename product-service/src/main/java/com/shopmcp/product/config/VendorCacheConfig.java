package com.shopmcp.product.config;

import com.github.benmanes.caffeine.cache.AsyncCache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.shopmcp.product.client.dto.VendorSummaryDto;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class VendorCacheConfig {

    @Bean
    AsyncCache<String, VendorSummaryDto> vendorCache(ProductProperties properties) {
        return Caffeine.newBuilder()
                .expireAfterWrite(properties.vendorCacheTtl())
                .maximumSize(properties.vendorCacheSize())
                .buildAsync();
    }
}
