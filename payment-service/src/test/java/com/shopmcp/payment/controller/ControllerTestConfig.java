package com.shopmcp.payment.controller;

import com.shopmcp.payment.client.InternalClientConfig;
import com.shopmcp.payment.config.ClockConfig;
import com.shopmcp.payment.config.ExportProperties;
import com.shopmcp.payment.config.PagingProperties;
import com.shopmcp.payment.config.WebSupportConfig;
import com.shopmcp.payment.security.SecuritySupportConfig;
import com.shopmcp.payment.web.CsvExporter;
import com.shopmcp.payment.web.Paging;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;

@TestConfiguration(proxyBeanMethods = false)
@Import({WebSupportConfig.class, SecuritySupportConfig.class, InternalClientConfig.class, CsvExporter.class,
        ClockConfig.class, Paging.class})
@EnableConfigurationProperties({ExportProperties.class, PagingProperties.class})
public class ControllerTestConfig {
}
