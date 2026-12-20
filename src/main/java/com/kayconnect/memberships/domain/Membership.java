package com.kayconnect.memberships.domain;

import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.common.persistence.AuditableEntity;
import com.kayconnect.common.persistence.DatabaseClock;
import com.kayconnect.memberships.MembershipStatus;
import com.kayconnect.memberships.MembershipView;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Appartenance d'un utilisateur à une organisation. Les références sont de simples identifiants
 * (pas d'association JPA) : les modules restent découplés et aucune requête N+1 n'est possible.
 */
@Entity
@Table(name = "memberships")
public class Membership extends AuditableEntity {

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "organization_id", nullable = false, updatable = false)
    private UUID organizationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private OrganizationRole role;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private MembershipStatus status;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private Instant joinedAt;

    @Column(name = "removed_at")
    private Instant removedAt;

    protected Membership() {
    }

    public Membership(UUID organizationId, UUID userId, OrganizationRole role) {
        this.organizationId = Objects.requireNonNull(organizationId, "organizationId");
        this.userId = Objects.requireNonNull(userId, "userId");
        this.role = Objects.requireNonNull(role, "role");
        this.status = MembershipStatus.ACTIVE;
        this.joinedAt = DatabaseClock.now();
    }

    public void changeRole(OrganizationRole newRole) {
        this.role = Objects.requireNonNull(newRole, "newRole");
    }

    public void remove() {
        this.status = MembershipStatus.REMOVED;
        this.removedAt = DatabaseClock.now();
    }

    public boolean isOwner() {
        return role == OrganizationRole.ORGANIZATION_OWNER;
    }

    public MembershipView toView() {
        return new MembershipView(getId(), organizationId, userId, role, status, joinedAt);
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public OrganizationRole getRole() {
        return role;
    }

    public MembershipStatus getStatus() {
        return status;
    }

    public Instant getJoinedAt() {
        return joinedAt;
    }

    public Instant getRemovedAt() {
        return removedAt;
    }
}
