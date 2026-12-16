package com.kayconect.profiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kayconect.identity.UserSummary;
import jakarta.persistence.EntityManagerFactory;
import java.util.UUID;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;

/**
 * Lister des profils avec photo ne déclenche pas une requête par profil (N+1).
 */
class ProfileQueryEfficiencyIT extends ProfileApiTestSupport {

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Test
    void listingProfilesWithPhotosUsesAConstantNumberOfQueries() throws Exception {
        UserSummary few = createActiveUser();
        withPhoto(few, createProfileId(few));
        UserSummary many = createActiveUser();
        for (int i = 0; i < 3; i++) {
            withPhoto(many, createProfileId(many));
        }

        long fewQueries = countQueries(few, 1);
        long manyQueries = countQueries(many, 3);

        assertThat(manyQueries).isEqualTo(fewQueries);
    }

    private void withPhoto(UserSummary owner, UUID profileId) throws Exception {
        mockMvc.perform(multipart(HttpMethod.PUT, "/api/v1/profiles/{id}/photo", profileId)
                        .file(new MockMultipartFile("file", "p.png", "image/png", png())).with(as(owner)))
                .andExpect(status().isOk());
    }

    private long countQueries(UserSummary owner, int expectedProfiles) throws Exception {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        mockMvc.perform(get("/api/v1/profiles").with(as(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(expectedProfiles))
                .andExpect(jsonPath("$.content[*].photoUrl").isNotEmpty());
        return statistics.getPrepareStatementCount();
    }
}
