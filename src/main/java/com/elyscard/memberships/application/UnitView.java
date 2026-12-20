package com.elyscard.memberships.application;

import com.elyscard.memberships.domain.UnitType;
import java.util.UUID;

public record UnitView(UUID id, UnitType type, String name, String description, UUID parentId) {
}
