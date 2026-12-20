package com.elyscard;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

/**
 * Vérifie les frontières du monolithe modulaire : pas de cycle entre modules et aucun accès
 * aux packages internes d'un autre module.
 */
class ModularityTests {

    private final ApplicationModules modules = ApplicationModules.of(ElysCardApplication.class);

    @Test
    void modulesRespectTheirBoundaries() {
        modules.verify();
    }
}
