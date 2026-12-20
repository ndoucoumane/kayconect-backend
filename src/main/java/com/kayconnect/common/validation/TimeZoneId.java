package com.kayconnect.common.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Identifiant de fuseau horaire IANA (ex. Africa/Dakar). La valeur {@code null} est acceptée.
 */
@Documented
@Constraint(validatedBy = TimeZoneIdValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface TimeZoneId {

    String message() default "doit être un fuseau horaire IANA valide";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
