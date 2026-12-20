package com.elyscard.support;

import com.elyscard.authentication.infrastructure.NotificationAccountEmailSender;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

/**
 * Infrastructure des tests d'intégration : base PostgreSQL et stockage S3 éphémères, horloge pilotable
 * et capture des emails à la place du SMTP. Le stockage est simulé par S3Mock : MinIO ne publie plus
 * d'images Docker publiques (téléchargement refusé sur quay.io et Docker Hub).
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    static final DockerImageName POSTGRES_IMAGE = DockerImageName.parse("postgres:16-alpine");
    static final DockerImageName S3_IMAGE = DockerImageName.parse("adobe/s3mock:5.2.3");
    static final int S3_PORT = 9090;

    @Bean
    @ServiceConnection
    PostgreSQLContainer<?> postgresContainer() {
        return new PostgreSQLContainer<>(POSTGRES_IMAGE);
    }

    @Bean
    S3MockContainer s3Container() {
        return new S3MockContainer();
    }

    /** S3Mock n'authentifie pas les requêtes : des identifiants quelconques suffisent. */
    @Bean
    DynamicPropertyRegistrar storageProperties(S3MockContainer s3) {
        return registry -> {
            registry.add("elyscard.storage.endpoint", s3::endpoint);
            registry.add("elyscard.storage.access-key", () -> "test-access-key");
            registry.add("elyscard.storage.secret-key", () -> "test-secret-key");
        };
    }

    /** Type dédié : PostgreSQLContainer est aussi un GenericContainer (injection sans ambiguïté). */
    static final class S3MockContainer extends GenericContainer<S3MockContainer> {

        S3MockContainer() {
            super(S3_IMAGE);
            withExposedPorts(S3_PORT);
            waitingFor(Wait.forHttp("/").forPort(S3_PORT));
        }

        String endpoint() {
            return "http://" + getHost() + ":" + getMappedPort(S3_PORT);
        }
    }

    @Bean
    @Primary
    MutableClock testClock() {
        return new MutableClock();
    }

    /** Prestataire en ligne simulé, en plus du prestataire manuel (notifications signées). */
    @Bean
    TestPaymentProvider testPaymentProvider() {
        return new TestPaymentProvider();
    }

    @Bean
    @Primary
    CapturingMailer capturingMailer() {
        return new CapturingMailer();
    }

    @Bean
    @Primary
    CapturingAccountEmailSender capturingAccountEmailSender(NotificationAccountEmailSender accountEmailSender) {
        return new CapturingAccountEmailSender(accountEmailSender);
    }
}
