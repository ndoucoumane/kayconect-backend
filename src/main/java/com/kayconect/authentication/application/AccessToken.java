package com.kayconect.authentication.application;

import java.time.Instant;

public record AccessToken(String value, Instant expiresAt) {
}
