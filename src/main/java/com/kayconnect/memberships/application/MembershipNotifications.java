package com.kayconnect.memberships.application;

import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.identity.UserService;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.memberships.MembershipStatus;
import com.kayconnect.memberships.OrganizationNameProvider;
import com.kayconnect.memberships.domain.Invitation;
import com.kayconnect.memberships.domain.Membership;
import com.kayconnect.memberships.infrastructure.MembershipRepository;
import com.kayconnect.notifications.NotificationCategory;
import com.kayconnect.notifications.NotificationRequest;
import com.kayconnect.notifications.NotificationService;
import java.util.EnumSet;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Notifications d'organisation liées aux membres : réponse à une invitation (à son auteur), départ d'un
 * collaborateur (aux propriétaires et administrateurs). Enregistrées dans la transaction de l'opération.
 */
@Component
class MembershipNotifications {

    private static final String SIGNATURE = "\n\nL'équipe KayConnect\nLe contact devient connexion.";

    private final NotificationService notificationService;
    private final MembershipRepository membershipRepository;
    private final UserService userService;
    private final OrganizationNameProvider organizationNames;
    private final String frontendBaseUrl;

    MembershipNotifications(NotificationService notificationService, MembershipRepository membershipRepository,
            UserService userService, OrganizationNameProvider organizationNames,
            @Value("${kayconnect.frontend.base-url}") String frontendBaseUrl) {
        this.notificationService = notificationService;
        this.membershipRepository = membershipRepository;
        this.userService = userService;
        this.organizationNames = organizationNames;
        this.frontendBaseUrl = frontendBaseUrl.endsWith("/")
                ? frontendBaseUrl.substring(0, frontendBaseUrl.length() - 1)
                : frontendBaseUrl;
    }

    void invitationAccepted(Invitation invitation, UserSummary member) {
        String organization = organizationNames.nameOf(invitation.getOrganizationId());
        notifyInviter(invitation, "INVITATION_ACCEPTED",
                "KayConnect — " + fullName(member) + " a rejoint " + organization,
                fullName(member) + " (" + member.email() + ") a accepté votre invitation et rejoint « " + organization
                        + " » en tant que " + InvitationMailDispatcher.roleLabel(invitation.getRole()) + ".\n\n"
                        + membersUrl(invitation.getOrganizationId()));
    }

    void invitationDeclined(Invitation invitation) {
        String organization = organizationNames.nameOf(invitation.getOrganizationId());
        notifyInviter(invitation, "INVITATION_DECLINED", "KayConnect — Invitation déclinée",
                invitation.getEmail() + " a décliné votre invitation à rejoindre « " + organization + " ».");
    }

    /**
     * @param voluntary départ du collaborateur, sinon retrait par un administrateur
     */
    void memberLeft(Membership membership, boolean voluntary) {
        UUID organizationId = membership.getOrganizationId();
        String organization = organizationNames.nameOf(organizationId);
        String name = userService.findUser(membership.getUserId()).map(MembershipNotifications::fullName)
                .orElse("Un collaborateur");
        String text = name + (voluntary ? " a quitté « " : " a été retiré(e) de « ") + organization + " ». "
                + "Les cartes d'entreprise qui lui étaient attribuées ont été suspendues et peuvent être réattribuées.\n\n"
                + membersUrl(organizationId);
        membershipRepository.findByOrganizationIdAndStatusAndRoleIn(organizationId, MembershipStatus.ACTIVE,
                        EnumSet.of(OrganizationRole.ORGANIZATION_OWNER, OrganizationRole.ORGANIZATION_ADMIN)).stream()
                .filter(manager -> !manager.getUserId().equals(membership.getUserId()))
                .forEach(manager -> notifyUser(manager.getUserId(), "MEMBER_LEFT",
                        "KayConnect — Départ d'un collaborateur de " + organization, text));
    }

    private void notifyInviter(Invitation invitation, String type, String subject, String text) {
        notifyUser(invitation.getInvitedBy(), type, subject, text);
    }

    private void notifyUser(UUID userId, String type, String subject, String text) {
        notificationService.enqueue(NotificationRequest.emailToUser(NotificationCategory.ORGANIZATION, type, userId,
                subject, "Bonjour,\n\n" + text + SIGNATURE));
    }

    private String membersUrl(UUID organizationId) {
        return "Gérer les membres :\n\n" + frontendBaseUrl + "/organizations/" + organizationId + "/members";
    }

    private static String fullName(UserSummary user) {
        return user.firstName() + " " + user.lastName();
    }
}
