package com.kayconnect.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.PlatformRole;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.support.ApiIntegrationTest;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Journal d'audit : entrées des actions sensibles, ajout seul, chaînage vérifiable.
 */
class AuditLogIT extends ApiIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void administrativeActionsAreChainedAndTheChainVerifies() throws Exception {
        UserSummary admin = superAdmin();
        UserSummary target = createActiveUser();
        mockMvc.perform(post("/api/v1/platform/users/{id}/suspend", target.id()).with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("reason", "Spam signalé"))))
                .andExpect(status().isOk());

        JsonNode entry = events(admin, Map.of("targetId", target.id().toString())).get(0);
        assertThat(entry.get("action").asText()).isEqualTo("USER_SUSPENDED");
        assertThat(entry.get("actorId").asText()).isEqualTo(admin.id().toString());
        assertThat(entry.get("targetType").asText()).isEqualTo("USER");
        assertThat(entry.at("/details/reason").asText()).isEqualTo("Spam signalé");
        assertThat(entry.at("/details/to").asText()).isEqualTo("SUSPENDED");
        assertThat(entry.get("hash").asText()).hasSize(64).isNotEqualTo(entry.get("previousHash").asText());

        JsonNode verification = ok(mockMvc.perform(get("/api/v1/platform/audit-events/verification").with(as(admin))));
        assertThat(verification.get("valid").asBoolean()).isTrue();
        assertThat(verification.get("checkedEntries").asLong()).isPositive();
        assertThat(verification.get("lastHash").asText()).hasSize(64);
    }

    @Test
    void theLogIsAppendOnlyAndTamperingIsDetected() throws Exception {
        UserSummary admin = superAdmin();
        UserSummary target = createActiveUser();
        mockMvc.perform(post("/api/v1/platform/users/{id}/deactivate", target.id()).with(as(admin)))
                .andExpect(status().isOk());
        JsonNode entry = events(admin, Map.of("targetId", target.id().toString())).get(0);
        long sequence = entry.get("sequence").asLong();

        assertThatThrownBy(() -> jdbcTemplate.update("update audit_events set action = 'USER_REACTIVATED' where sequence = ?",
                sequence)).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbcTemplate.update("delete from audit_events where sequence = ?", sequence))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbcTemplate.execute("truncate audit_events")).isInstanceOf(DataAccessException.class);

        // Altération directe en contournant les triggers (accès privilégié à la base), puis vérification.
        String original = jdbcTemplate.queryForObject("select details from audit_events where sequence = ?", String.class,
                sequence);
        jdbcTemplate.execute("alter table audit_events disable trigger trg_audit_events_immutable");
        try {
            jdbcTemplate.update("update audit_events set details = '{\"reason\":\"falsifié\"}' where sequence = ?", sequence);
            JsonNode tampered = ok(mockMvc.perform(get("/api/v1/platform/audit-events/verification").with(as(admin))));
            assertThat(tampered.get("valid").asBoolean()).isFalse();
            assertThat(tampered.get("firstInvalidSequence").asLong()).isEqualTo(sequence);
        } finally {
            jdbcTemplate.update("update audit_events set details = ? where sequence = ?", original, sequence);
            jdbcTemplate.execute("alter table audit_events enable trigger trg_audit_events_immutable");
        }
        assertThat(ok(mockMvc.perform(get("/api/v1/platform/audit-events/verification").with(as(admin))))
                .get("valid").asBoolean()).isTrue();
    }

    @Test
    void sensitiveUserActionsAreAuditedAndRejectedActionsAreNot() throws Exception {
        UserSummary admin = superAdmin();
        UserSummary user = registerVerified();
        mockMvc.perform(post("/api/v1/platform/users/{id}/suspend", admin.id()).with(as(admin)))
                .andExpect(status().isUnprocessableEntity());
        assertThat(events(admin, Map.of("targetId", admin.id().toString()))).isEmpty();

        JsonNode tokens = login(user.email(), PASSWORD);
        mockMvc.perform(put("/api/v1/users/me/password")
                        .with(bearer(tokens)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("currentPassword", PASSWORD, "newPassword", "Un-autre-mot-de-passe-77"))))
                .andExpect(status().isNoContent());
        JsonNode entry = events(admin, Map.of("action", "PASSWORD_CHANGED", "targetId", user.id().toString())).get(0);
        assertThat(entry.get("actorId").asText()).isEqualTo(user.id().toString());
        assertThat(entry.get("details").toString()).doesNotContain("Un-autre-mot-de-passe-77");

        mockMvc.perform(get("/api/v1/platform/audit-events").with(as(user)))
                .andExpect(status().isForbidden());
    }

    private UserSummary superAdmin() {
        return userService.changePlatformRole(createActiveUser().id(), PlatformRole.SUPER_ADMIN);
    }

    private JsonNode events(UserSummary admin, Map<String, String> filters) throws Exception {
        var request = get("/api/v1/platform/audit-events").with(as(admin));
        filters.forEach(request::param);
        return ok(mockMvc.perform(request)).get("content");
    }

    private JsonNode ok(ResultActions actions) throws Exception {
        return readJson(actions.andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }
}
