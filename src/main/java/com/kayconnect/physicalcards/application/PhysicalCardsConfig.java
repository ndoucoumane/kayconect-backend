package com.kayconnect.physicalcards.application;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(PhysicalCardsProperties.class)
class PhysicalCardsConfig {
}
