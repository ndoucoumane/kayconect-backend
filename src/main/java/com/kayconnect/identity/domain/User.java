package com.kayconnect.identity.domain;

import com.kayconnect.common.persistence.AuditableEntity;
import com.kayconnect.identity.PlatformRole;
import com.kayconnect.identity.UserStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.util.Locale;
import java.util.Objects;

@Entity
@Table(name = "users")
public class User extends AuditableEntity {

    public static final String DEFAULT_LOCALE = "fr";

    @Column(name = "email", nullable = false, updatable = false)
    private String email;

    @Column(name = "first_name", nullable = false)
    private String firstName;

    @Column(name = "last_name", nullable = false)
    private String lastName;

    @Column(name = "phone")
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private UserStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "platform_role", nullable = false)
    private PlatformRole platformRole;

    @Column(name = "locale", nullable = false)
    private String locale;

    protected User() {
    }

    public User(String email, String firstName, String lastName, String phone, String locale) {
        this.email = normalizeEmail(email);
        this.status = UserStatus.PENDING_VERIFICATION;
        this.platformRole = PlatformRole.NONE;
        updateProfile(firstName, lastName, phone, locale == null ? DEFAULT_LOCALE : locale);
    }

    public static String normalizeEmail(String email) {
        return Objects.requireNonNull(email, "email").trim().toLowerCase(Locale.ROOT);
    }

    public void updateProfile(String firstName, String lastName, String phone, String locale) {
        this.firstName = firstName.trim();
        this.lastName = lastName.trim();
        this.phone = phone;
        this.locale = locale;
    }

    public void changeStatus(UserStatus status) {
        this.status = Objects.requireNonNull(status, "status");
    }

    public void changePlatformRole(PlatformRole platformRole) {
        this.platformRole = Objects.requireNonNull(platformRole, "platformRole");
    }

    public String getEmail() {
        return email;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getPhone() {
        return phone;
    }

    public UserStatus getStatus() {
        return status;
    }

    public PlatformRole getPlatformRole() {
        return platformRole;
    }

    public String getLocale() {
        return locale;
    }
}
