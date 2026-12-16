package com.kayconect.authentication.application;

import com.kayconect.identity.UserSummary;

public record AccountDetails(UserSummary user, boolean emailVerified) {
}
