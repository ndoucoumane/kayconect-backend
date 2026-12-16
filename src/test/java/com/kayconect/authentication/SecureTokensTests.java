package com.kayconect.authentication;

import static org.assertj.core.api.Assertions.assertThat;

import com.kayconect.authentication.application.SecureTokens;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SecureTokensTests {

    @Test
    void generatesUrlSafe256BitTokensWithoutCollision() {
        Set<String> tokens = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            tokens.add(SecureTokens.generate());
        }
        assertThat(tokens).hasSize(1000).allMatch(token -> token.matches("^[A-Za-z0-9_-]{43}$"));
    }

    @Test
    void hashIsStableSha256Hex() {
        assertThat(SecureTokens.hash("kayconect"))
                .hasSize(64)
                .matches("^[0-9a-f]{64}$")
                .isEqualTo(SecureTokens.hash("kayconect"))
                .isNotEqualTo(SecureTokens.hash("kayconect "));
    }

    @Test
    void comparesHashesSafely() {
        String hash = SecureTokens.hash("secret");
        assertThat(SecureTokens.matches(hash, SecureTokens.hash("secret"))).isTrue();
        assertThat(SecureTokens.matches(hash, SecureTokens.hash("other"))).isFalse();
        assertThat(SecureTokens.matches(null, hash)).isFalse();
        assertThat(SecureTokens.matches(hash, null)).isFalse();
    }
}
