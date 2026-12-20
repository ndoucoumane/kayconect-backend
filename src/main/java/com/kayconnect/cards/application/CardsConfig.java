package com.kayconnect.cards.application;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(PublicUrlProperties.class)
class CardsConfig {
}
