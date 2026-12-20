package com.kayconnect.authentication;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.kayconnect.authentication.application.PasswordPolicy;
import com.kayconnect.common.exception.BusinessRuleException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PasswordPolicyTests {

    private static final String EMAIL = "awa.diop@example.sn";
    private final PasswordPolicy policy = new PasswordPolicy();

    @ParameterizedTest
    @ValueSource(strings = {"une phrase de passe", "Xk9#mP2$vL", "tèranga-dakar-2026", "0123456789abcdef"})
    void acceptsLongEnoughNonTrivialPasswords(String password) {
        assertThatCode(() -> policy.check(password, EMAIL)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "court", "123456789",
        "awa.diop@example.sn", "AWA.DIOP@EXAMPLE.SN", "awa.diop-2026",
        "aaaaaaaaaaaa", "abababababab",
        "motdepasse123", "AZERTYUIOP", "password123"
    })
    void rejectsTrivialPasswords(String password) {
        assertThatThrownBy(() -> policy.check(password, EMAIL))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("WEAK_PASSWORD");
    }

    @ParameterizedTest
    @ValueSource(ints = {129, 500})
    void rejectsOverlyLongPasswords(int length) {
        assertThatThrownBy(() -> policy.check("x1".repeat(length), EMAIL)).isInstanceOf(BusinessRuleException.class);
    }
}
