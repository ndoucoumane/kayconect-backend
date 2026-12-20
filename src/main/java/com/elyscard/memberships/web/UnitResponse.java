package com.elyscard.memberships.web;

import com.elyscard.memberships.application.UnitView;
import com.elyscard.memberships.domain.UnitType;
import java.util.UUID;

public record UnitResponse(UUID id, UnitType type, String name, String description, UUID parentId) {

    static UnitResponse from(UnitView view) {
        return new UnitResponse(view.id(), view.type(), view.name(), view.description(), view.parentId());
    }
}
