package com.kayconnect.administration.application;

import com.kayconnect.audit.AuditLog;
import com.kayconnect.authorization.AuthorizationService;
import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.identity.PlatformRole;
import com.kayconnect.identity.UserService;
import com.kayconnect.identity.UserStatus;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.memberships.MembershipService;
import com.kayconnect.memberships.MembershipView;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Administration des comptes (SUPER_ADMIN) : recherche, suspension (sessions révoquées), réactivation,
 * désactivation, rôle plateforme. Un administrateur n'agit jamais sur son propre compte, et la
 * plateforme conserve au moins un administrateur actif. Chaque action est auditée.
 */
@Service
@Transactional(readOnly = true)
public class PlatformUserService {

    private static final int MEMBERSHIPS_SHOWN = 100;

    private final UserService userService;
    private final MembershipService membershipService;
    private final AuthorizationService authorizationService;
    private final AuditLog auditLog;

    PlatformUserService(UserService userService, MembershipService membershipService,
            AuthorizationService authorizationService, AuditLog auditLog) {
        this.userService = userService;
        this.membershipService = membershipService;
        this.authorizationService = authorizationService;
        this.auditLog = auditLog;
    }

    public record PlatformUser(UserSummary user, List<MembershipView> memberships) {
    }

    public Page<UserSummary> search(String query, UserStatus status, PlatformRole platformRole, Pageable pageable) {
        authorizationService.platformContext();
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        return userService.search(query, status, platformRole, sorted);
    }

    public PlatformUser get(UUID userId) {
        authorizationService.platformContext();
        return details(userService.getUser(userId));
    }

    @Transactional
    public PlatformUser suspend(UUID userId, String reason) {
        return changeStatus(userId, EnumSet.of(UserStatus.ACTIVE, UserStatus.PENDING_VERIFICATION),
                UserStatus.SUSPENDED, "USER_SUSPENDED", reason);
    }

    @Transactional
    public PlatformUser reactivate(UUID userId, String reason) {
        return changeStatus(userId, EnumSet.of(UserStatus.SUSPENDED, UserStatus.DEACTIVATED), UserStatus.ACTIVE,
                "USER_REACTIVATED", reason);
    }

    @Transactional
    public PlatformUser deactivate(UUID userId, String reason) {
        return changeStatus(userId, EnumSet.of(UserStatus.ACTIVE, UserStatus.PENDING_VERIFICATION,
                UserStatus.SUSPENDED), UserStatus.DEACTIVATED, "USER_DEACTIVATED", reason);
    }

    @Transactional
    public PlatformUser changePlatformRole(UUID userId, PlatformRole role, String reason) {
        UserSummary target = requireOtherUser(userId);
        if (target.platformRole() == role) {
            return details(target);
        }
        if (target.platformRole() == PlatformRole.SUPER_ADMIN) {
            requireAnotherActiveSuperAdmin(userId);
        }
        UserSummary updated = userService.changePlatformRole(userId, role);
        auditLog.record("PLATFORM_ROLE_CHANGED", "USER", userId, null, AuditLog.details("email", target.email(),
                "from", target.platformRole(), "to", role, "reason", reason));
        return details(updated);
    }

    private PlatformUser changeStatus(UUID userId, Set<UserStatus> allowed, UserStatus target, String action,
            String reason) {
        UserSummary user = requireOtherUser(userId);
        if (!allowed.contains(user.status())) {
            throw new BusinessRuleException("USER_STATUS_INVALID",
                    "Un compte « " + user.status() + " » ne peut pas passer à « " + target + " ».");
        }
        if (user.platformRole() == PlatformRole.SUPER_ADMIN && target != UserStatus.ACTIVE) {
            requireAnotherActiveSuperAdmin(userId);
        }
        UserSummary updated = userService.changeStatus(userId, target);
        auditLog.record(action, "USER", userId, null, AuditLog.details("email", user.email(), "from", user.status(),
                "to", target, "reason", reason));
        return details(updated);
    }

    /** L'administrateur courant n'agit pas sur son propre compte. */
    private UserSummary requireOtherUser(UUID userId) {
        UUID adminId = authorizationService.platformContext().userId();
        if (adminId.equals(userId)) {
            throw new BusinessRuleException("SELF_ADMINISTRATION_FORBIDDEN",
                    "Un administrateur ne peut pas modifier son propre compte depuis l'administration.");
        }
        return userService.getUser(userId);
    }

    private void requireAnotherActiveSuperAdmin(UUID userId) {
        if (userService.lockActiveSuperAdmins().stream().noneMatch(id -> !id.equals(userId))) {
            throw new BusinessRuleException("LAST_SUPER_ADMIN",
                    "La plateforme doit conserver au moins un administrateur actif.");
        }
    }

    private PlatformUser details(UserSummary user) {
        return new PlatformUser(user, membershipService.findActiveMembershipsOfUser(user.id(),
                PageRequest.of(0, MEMBERSHIPS_SHOWN)).getContent());
    }
}
