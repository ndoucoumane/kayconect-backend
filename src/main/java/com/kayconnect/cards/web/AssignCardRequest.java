package com.kayconnect.cards.web;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record AssignCardRequest(@NotNull UUID membershipId) {
}
