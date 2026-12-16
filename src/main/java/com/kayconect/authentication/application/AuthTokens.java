package com.kayconect.authentication.application;

public record AuthTokens(AccessToken accessToken, IssuedSession session) {
}
