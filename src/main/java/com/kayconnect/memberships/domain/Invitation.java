package com.kayconnect.memberships.domain;

import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.common.persistence.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Invitation à rejoindre une organisation. Le token n'est connu que par son empreinte ; il change à
 * chaque renvoi.
 */
@Entity
@Table(name = "organization_invitations")
public class Invitation extends AuditableEntity {

    @Column(name = "organization_id", nullable = false, updatable = false)
    private UUID organizationId;

    @Column(name = "email", nullable = false, updatable = false)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, updatable = false)
    private OrganizationRole role;

    @Column(name = "token_hash", nullable = false)
    private String tokenHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private InvitationStatus status;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "invited_by", nullable = false, updatable = false)
    private UUID invitedBy;

    @Column(name = "responded_at")
    private Instant respondedAt;

    @Column(name = "accepted_user_id")
    private UUID acceptedUserId;

    @Column(name = "last_sent_at", nullable = false)
    private Instant lastSentAt;

    protected Invitation() {
    }

    public Invitation(UUID organizationId, String email, OrganizationRole role, String tokenHash, Instant expiresAt,
            UUID invitedBy, Instant now) {
        this.organizationId = Objects.requireNonNull(organizationId, "organizationId");
        this.email = Objects.requireNonNull(email, "email");
        this.role = Objects.requireNonNull(role, "role");
        this.tokenHash = Objects.requireNonNull(tokenHash, "tokenHash");
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt");
        this.invitedBy = Objects.requireNonNull(invitedBy, "invitedBy");
        this.status = InvitationStatus.PENDING;
        this.lastSentAt = now;
    }

    public InvitationStatus statusAt(Instant now) {
        return status == InvitationStatus.PENDING && !expiresAt.isAfter(now) ? InvitationStatus.EXPIRED : status;
    }

    public void accept(UUID userId, Instant now) {
        requireAnswerable(now);
        status = InvitationStatus.ACCEPTED;
        acceptedUserId = Objects.requireNonNull(userId, "userId");
        respondedAt = now;
    }

    public void decline(Instant now) {
        requireAnswerable(now);
        status = InvitationStatus.DECLINED;
        respondedAt = now;
    }

    /** Possible tant que l'invitation n'a pas reçu de réponse (y compris expirée). */
    public void revoke(Instant now) {
        requirePending();
        status = InvitationStatus.REVOKED;
        respondedAt = now;
    }

    /** Nouveau token et nouvelle échéance (y compris pour une invitation expirée). */
    public void renew(String newTokenHash, Instant newExpiresAt, Instant now) {
        requirePending();
        tokenHash = Objects.requireNonNull(newTokenHash, "newTokenHash");
        expiresAt = newExpiresAt;
        lastSentAt = now;
    }

    private void requireAnswerable(Instant now) {
        requirePending();
        if (!expiresAt.isAfter(now)) {
            throw new BusinessRuleException("INVITATION_EXPIRED", "Cette invitation a expiré.");
        }
    }

    private void requirePending() {
        if (status != InvitationStatus.PENDING) {
            throw new BusinessRuleException("INVITATION_NOT_PENDING", "Cette invitation n'est plus en attente.");
        }
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public String getEmail() {
        return email;
    }

    public OrganizationRole getRole() {
        return role;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public UUID getInvitedBy() {
        return invitedBy;
    }

    public Instant getRespondedAt() {
        return respondedAt;
    }

    public UUID getAcceptedUserId() {
        return acceptedUserId;
    }

    public Instant getLastSentAt() {
        return lastSentAt;
    }
}
