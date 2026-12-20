package com.kayconnect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.support.ApiIntegrationTest;
import jakarta.persistence.EntityManagerFactory;
import java.util.UUID;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Prévention des requêtes N+1 : le nombre de requêtes SQL d'un listing ne dépend pas du nombre
 * d'éléments retournés.
 */
class QueryEfficiencyIT extends ApiIntegrationTest {

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Test
    void listingMembersUsesAConstantNumberOfQueries() throws Exception {
        UserSummary smallOwner = createActiveUser();
        UUID small = createOrganization(smallOwner);
        addMember(smallOwner, small, createActiveUser(), OrganizationRole.MEMBER);

        UserSummary largeOwner = createActiveUser();
        UUID large = createOrganization(largeOwner);
        for (int i = 0; i < 8; i++) {
            addMember(largeOwner, large, createActiveUser(), OrganizationRole.MEMBER);
        }

        long smallCount = countQueries(() -> mockMvc
                .perform(get("/api/v1/organizations/{id}/members", small).with(as(smallOwner)))
                .andExpect(status().isOk()));
        long largeCount = countQueries(() -> mockMvc
                .perform(get("/api/v1/organizations/{id}/members", large).with(as(largeOwner)))
                .andExpect(status().isOk()));

        assertThat(largeCount).isEqualTo(smallCount);
    }

    @Test
    void listingMyOrganizationsUsesAConstantNumberOfQueries() throws Exception {
        UserSummary fewOrganizations = createActiveUser();
        createOrganization(fewOrganizations);
        UserSummary manyOrganizations = createActiveUser();
        for (int i = 0; i < 8; i++) {
            createOrganization(manyOrganizations);
        }

        long fewCount = countQueries(() -> mockMvc
                .perform(get("/api/v1/organizations").with(as(fewOrganizations)))
                .andExpect(status().isOk()));
        long manyCount = countQueries(() -> mockMvc
                .perform(get("/api/v1/organizations").with(as(manyOrganizations)))
                .andExpect(status().isOk()));

        assertThat(manyCount).isEqualTo(fewCount);
    }

    private long countQueries(ThrowingRunnable action) throws Exception {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        action.run();
        return statistics.getPrepareStatementCount();
    }

    @FunctionalInterface
    private interface ThrowingRunnable {
        void run() throws Exception;
    }
}
