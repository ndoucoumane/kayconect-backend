package com.kayconnect.memberships.application;

import com.kayconnect.memberships.domain.UnitType;
import java.util.UUID;

public record UnitView(UUID id, UnitType type, String name, String description, UUID parentId) {
}
