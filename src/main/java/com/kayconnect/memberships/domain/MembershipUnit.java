package com.kayconnect.memberships.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

/**
 * Appartenance d'un collaborateur à un département ou une équipe.
 */
@Entity
@Table(name = "membership_units")
public class MembershipUnit {

    @EmbeddedId
    private Key id;

    @Enumerated(EnumType.STRING)
    @Column(name = "unit_type", nullable = false, updatable = false)
    private UnitType unitType;

    protected MembershipUnit() {
    }

    public MembershipUnit(UUID membershipId, OrganizationUnit unit) {
        this.id = new Key(membershipId, unit.getId());
        this.unitType = unit.getType();
    }

    public UUID getMembershipId() {
        return id.membershipId;
    }

    public UUID getUnitId() {
        return id.unitId;
    }

    public UnitType getUnitType() {
        return unitType;
    }

    @Embeddable
    public static class Key implements Serializable {

        @Column(name = "membership_id", nullable = false, updatable = false)
        private UUID membershipId;

        @Column(name = "unit_id", nullable = false, updatable = false)
        private UUID unitId;

        protected Key() {
        }

        Key(UUID membershipId, UUID unitId) {
            this.membershipId = membershipId;
            this.unitId = unitId;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && Objects.equals(membershipId, key.membershipId)
                    && Objects.equals(unitId, key.unitId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(membershipId, unitId);
        }
    }
}
