package com.kayconnect.invoicing.application;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(InvoiceProperties.class)
class InvoicingConfig {
}
