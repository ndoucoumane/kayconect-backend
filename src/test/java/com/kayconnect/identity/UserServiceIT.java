package com.kayconnect.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.kayconnect.common.exception.ConflictException;
import com.kayconnect.support.ApiIntegrationTest;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class UserServiceIT extends ApiIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void createsUserWithNormalizedEmailAndDefaults() {
        String email = uniqueEmail();

        UserSummary user = userService.createUser(
                new CreateUserCommand("  " + email.toUpperCase() + " ", " Awa ", "Diop", "+221771234567", null));

        assertThat(user.id()).isNotNull();
        assertThat(user.email()).isEqualTo(email);
        assertThat(user.firstName()).isEqualTo("Awa");
        assertThat(user.phone()).isEqualTo("+221771234567");
        assertThat(user.status()).isEqualTo(UserStatus.PENDING_VERIFICATION);
        assertThat(user.platformRole()).isEqualTo(PlatformRole.NONE);
        assertThat(user.locale()).isEqualTo("fr");
        assertThat(user.createdAt()).isNotNull();
        assertThat(user.updatedAt()).isNotNull();
        assertThat(userService.findByEmail(email.toUpperCase())).contains(user);
    }

    @Test
    void emailIsUniqueIgnoringCase() {
        String email = uniqueEmail();
        userService.createUser(new CreateUserCommand(email, "Awa", "Diop", null, null));

        assertThatThrownBy(() -> userService.createUser(
                new CreateUserCommand(email.toUpperCase(), "Moussa", "Sow", null, null)))
                .isInstanceOf(ConflictException.class)
                .extracting("code").isEqualTo("EMAIL_ALREADY_USED");
    }

    @Test
    void rejectsInvalidPersonalInformation() {
        assertThatThrownBy(() -> userService.createUser(new CreateUserCommand("not-an-email", "", "Diop", "0771234567", "FR")))
                .isInstanceOf(ConstraintViolationException.class)
                .satisfies(ex -> assertThat(((ConstraintViolationException) ex).getConstraintViolations())
                        .extracting(violation -> violation.getPropertyPath().toString())
                        .anySatisfy(path -> assertThat(path).endsWith("email"))
                        .anySatisfy(path -> assertThat(path).endsWith("firstName"))
                        .anySatisfy(path -> assertThat(path).endsWith("phone"))
                        .anySatisfy(path -> assertThat(path).endsWith("locale")));
    }

    @Test
    void updatesPersonalInformationAndRecordsTheAuthor() throws Exception {
        UserSummary user = createActiveUser();

        UserSummary updated = runAs(user, () -> userService.updateProfile(
                user.id(), new UpdateUserProfileCommand("Aïssatou", "Fall", "+33612345678", "en")));

        assertThat(updated.firstName()).isEqualTo("Aïssatou");
        assertThat(updated.lastName()).isEqualTo("Fall");
        assertThat(updated.phone()).isEqualTo("+33612345678");
        assertThat(updated.locale()).isEqualTo("en");
        assertThat(updated.updatedAt()).isAfterOrEqualTo(user.updatedAt());
        assertThat(updated.createdAt()).isEqualTo(user.createdAt());
        assertThat(jdbcTemplate.queryForMap("select created_by, updated_by from users where id = ?", user.id()))
                .containsEntry("created_by", null)
                .containsEntry("updated_by", user.id());
    }

    @Test
    void managesAccountStatusAndPlatformRole() {
        UserSummary user = createActiveUser();

        assertThat(userService.changeStatus(user.id(), UserStatus.SUSPENDED).status()).isEqualTo(UserStatus.SUSPENDED);
        assertThat(userService.changePlatformRole(user.id(), PlatformRole.SUPER_ADMIN).platformRole())
                .isEqualTo(PlatformRole.SUPER_ADMIN);
    }

    @Test
    void loadsSeveralUsersInOneCall() {
        UserSummary first = createActiveUser();
        UserSummary second = createActiveUser();

        assertThat(userService.findAllByIds(List.of(first.id(), second.id(), UUID.randomUUID())))
                .extracting(UserSummary::id)
                .containsExactlyInAnyOrder(first.id(), second.id());
        assertThat(userService.findAllByIds(List.of())).isEmpty();
    }
}
