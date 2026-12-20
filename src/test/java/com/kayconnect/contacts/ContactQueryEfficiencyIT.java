package com.kayconnect.contacts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kayconnect.identity.UserSummary;
import jakarta.persistence.EntityManagerFactory;
import java.util.List;
import java.util.Map;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Lister des contacts avec leurs tags ne déclenche pas une requête par contact (N+1).
 */
class ContactQueryEfficiencyIT extends ContactTestSupport {

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Test
    void listingContactsUsesAConstantNumberOfQueries() throws Exception {
        UserSummary few = createActiveUser();
        createContact(few, Map.of("tags", List.of("a", "b")));
        UserSummary many = createActiveUser();
        for (int i = 0; i < 8; i++) {
            createContact(many, Map.of("tags", List.of("a", "b", "c")));
        }

        assertThat(queries(many)).isEqualTo(queries(few));
    }

    private long queries(UserSummary user) throws Exception {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        mockMvc.perform(get("/api/v1/contacts").with(as(user))).andExpect(status().isOk());
        return statistics.getPrepareStatementCount();
    }
}
