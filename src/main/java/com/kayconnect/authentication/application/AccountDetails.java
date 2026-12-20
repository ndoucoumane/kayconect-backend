package com.kayconnect.authentication.application;

import com.kayconnect.identity.UserSummary;

public record AccountDetails(UserSummary user, boolean emailVerified) {
}
