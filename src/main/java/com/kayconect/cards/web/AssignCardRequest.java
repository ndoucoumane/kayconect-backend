package com.kayconect.cards.web;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record AssignCardRequest(@NotNull UUID membershipId) {
}
