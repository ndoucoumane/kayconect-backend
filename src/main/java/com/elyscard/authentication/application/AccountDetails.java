package com.elyscard.authentication.application;

import com.elyscard.identity.UserSummary;

public record AccountDetails(UserSummary user, boolean emailVerified) {
}
