package com.kayconnect.memberships.web;

import com.kayconnect.authorization.OrganizationRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record InvitationRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @NotNull OrganizationRole role) {

    public InvitationRequest {
        email = email == null ? null : email.strip();
    }
}
