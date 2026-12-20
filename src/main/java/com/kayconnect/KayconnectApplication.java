package com.kayconnect;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Point d'entrée du backend KayConnect.
 *
 * <p>L'application est un monolithe modulaire : chaque sous-package direct de {@code com.kayconnect}
 * est un module métier dont les frontières sont vérifiées par Spring Modulith.
 */
@SpringBootApplication
public class KayconnectApplication {

    public static void main(String[] args) {
        SpringApplication.run(KayconnectApplication.class, args);
    }
}
