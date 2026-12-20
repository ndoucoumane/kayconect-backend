package com.kayconnect.memberships.web;

import com.kayconnect.memberships.application.UnitView;
import com.kayconnect.memberships.domain.UnitType;
import java.util.UUID;

public record UnitResponse(UUID id, UnitType type, String name, String description, UUID parentId) {

    static UnitResponse from(UnitView view) {
        return new UnitResponse(view.id(), view.type(), view.name(), view.description(), view.parentId());
    }
}
