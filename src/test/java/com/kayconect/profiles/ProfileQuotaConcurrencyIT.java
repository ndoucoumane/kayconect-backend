package com.kayconect.profiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.kayconect.identity.UserSummary;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Créations simultanées : le verrou par utilisateur empêche de dépasser le quota.
 */
class ProfileQuotaConcurrencyIT extends ProfileApiTestSupport {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void concurrentCreationsNeverExceedTheQuota() throws Exception {
        UserSummary owner = createActiveUser();
        CountDownLatch start = new CountDownLatch(1);
        Callable<Integer> create = () -> {
            start.await();
            return mockMvc.perform(post("/api/v1/profiles").with(as(owner)).contentType(MediaType.APPLICATION_JSON)
                            .content(json(Map.of("firstName", "Awa", "lastName", "Diop"))))
                    .andReturn().getResponse().getStatus();
        };

        ExecutorService executor = Executors.newFixedThreadPool(6);
        List<Integer> statuses = new ArrayList<>();
        try {
            List<Future<Integer>> futures = new ArrayList<>();
            for (int i = 0; i < 6; i++) {
                futures.add(executor.submit(create));
            }
            start.countDown();
            for (Future<Integer> future : futures) {
                statuses.add(future.get());
            }
        } finally {
            executor.shutdownNow();
        }

        assertThat(statuses).filteredOn(status -> status == 201).hasSize(3);
        assertThat(statuses).filteredOn(status -> status == 422).hasSize(3);
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from professional_profiles where owner_user_id = ?", Integer.class, owner.id()))
                .isEqualTo(3);
    }
}
