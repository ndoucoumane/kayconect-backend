package com.elyscard;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Point d'entrée du backend ElysCard.
 *
 * <p>L'application est un monolithe modulaire : chaque sous-package direct de {@code com.elyscard}
 * est un module métier dont les frontières sont vérifiées par Spring Modulith.
 */
@SpringBootApplication
public class ElysCardApplication {

    public static void main(String[] args) {
        SpringApplication.run(ElysCardApplication.class, args);
    }
}
