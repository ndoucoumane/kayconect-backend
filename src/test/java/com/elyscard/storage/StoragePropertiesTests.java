package com.elyscard.storage;

import static org.assertj.core.api.Assertions.assertThat;

import com.elyscard.storage.config.StorageProperties;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class StoragePropertiesTests {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void acceptsACompleteConfiguration() {
        assertThat(validator.validate(new StorageProperties("https://s3.example.com", "eu-west-3", "elyscard",
                "access", "secret", false, false, Duration.ofHours(1)))).isEmpty();
    }

    @Test
    void rejectsUnresolvedEnvironmentPlaceholders() {
        StorageProperties unresolved = new StorageProperties("${ELYSCARD_STORAGE_ENDPOINT}", "us-east-1", "elyscard",
                "${ELYSCARD_STORAGE_ACCESS_KEY}", "${ELYSCARD_STORAGE_SECRET_KEY}", true, false, Duration.ofHours(1));

        assertThat(validator.validate(unresolved))
                .extracting(ConstraintViolation::getPropertyPath)
                .extracting(Object::toString)
                .containsExactlyInAnyOrder("endpoint", "accessKey", "secretKey");
    }
}
