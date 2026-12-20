package com.kayconnect.notifications.application;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(NotificationsProperties.class)
class NotificationsConfig {
}
