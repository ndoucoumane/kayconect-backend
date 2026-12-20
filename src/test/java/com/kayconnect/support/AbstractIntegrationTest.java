package com.kayconnect.support;

import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Base des tests d'intégration : contexte Spring complet, MockMvc et PostgreSQL via Testcontainers.
 * Le contexte (et donc le conteneur) est partagé entre les classes de test grâce au cache Spring.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
public abstract class AbstractIntegrationTest {
}
