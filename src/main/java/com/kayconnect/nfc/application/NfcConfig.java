package com.kayconnect.nfc.application;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(NfcProperties.class)
class NfcConfig {
}
