package com.kayconect.design.application;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(DesignProperties.class)
class DesignConfiguration {
}
