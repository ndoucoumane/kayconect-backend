package com.kayconect.memberships.application;

import com.kayconect.memberships.domain.UnitType;
import java.util.UUID;

public record UnitView(UUID id, UnitType type, String name, String description, UUID parentId) {
}
