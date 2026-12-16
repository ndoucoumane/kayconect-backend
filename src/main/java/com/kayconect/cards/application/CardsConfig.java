package com.kayconect.cards.application;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({CardProperties.class, PublicUrlProperties.class})
class CardsConfig {
}
