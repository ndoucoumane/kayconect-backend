package com.kayconnect.support;

import com.kayconnect.authentication.infrastructure.NotificationAccountEmailSender;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.MinIOContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Infrastructure des tests d'intégration : base PostgreSQL et stockage MinIO éphémères
 * (mêmes versions que Docker Compose), horloge pilotable et capture des emails à la place du SMTP.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    static final DockerImageName POSTGRES_IMAGE = DockerImageName.parse("postgres:16-alpine");
    static final DockerImageName MINIO_IMAGE = DockerImageName
            .parse("quay.io/minio/minio:RELEASE.2025-09-07T16-13-09Z")
            .asCompatibleSubstituteFor("minio/minio");

    @Bean
    @ServiceConnection
    PostgreSQLContainer<?> postgresContainer() {
        return new PostgreSQLContainer<>(POSTGRES_IMAGE);
    }

    @Bean
    MinIOContainer minioContainer() {
        return new MinIOContainer(MINIO_IMAGE);
    }

    @Bean
    DynamicPropertyRegistrar storageProperties(MinIOContainer minio) {
        return registry -> {
            registry.add("kayconnect.storage.endpoint", minio::getS3URL);
            registry.add("kayconnect.storage.access-key", minio::getUserName);
            registry.add("kayconnect.storage.secret-key", minio::getPassword);
        };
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
