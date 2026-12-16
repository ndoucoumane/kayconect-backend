package com.kayconect;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Point d'entrée du backend KayConect.
 *
 * <p>L'application est un monolithe modulaire : chaque sous-package direct de {@code com.kayconect}
 * est un module métier dont les frontières sont vérifiées par Spring Modulith.
 */
@SpringBootApplication
public class KayconectApplication {

    public static void main(String[] args) {
        SpringApplication.run(KayconectApplication.class, args);
    }
}
