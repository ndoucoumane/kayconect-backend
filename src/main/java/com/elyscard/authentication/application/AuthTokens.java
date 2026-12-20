package com.elyscard.authentication.application;

public record AuthTokens(AccessToken accessToken, IssuedSession session) {
}
