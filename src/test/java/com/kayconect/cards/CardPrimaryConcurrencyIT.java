package com.kayconect.cards;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconect.identity.UserSummary;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Plusieurs cartes désignées principales simultanément : il en reste exactement une, sans erreur.
 */
class CardPrimaryConcurrencyIT extends CardApiTestSupport {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @RepeatedTest(3)
    void concurrentMakePrimaryLeavesExactlyOnePrimary() throws Exception {
        UserSummary owner = createActiveUser();
        UUID profileId = createProfile(owner);
        List<JsonNode> cards = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            cards.add(createCard(owner, profileId));
        }

        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(cards.size());
        List<Integer> statuses = new ArrayList<>();
        try {
            List<Future<Integer>> futures = new ArrayList<>();
            for (JsonNode card : cards) {
                Callable<Integer> makePrimary = () -> {
                    start.await();
                    return mockMvc.perform(post("/api/v1/cards/{id}/make-primary", card.get("id").asText())
                            .with(as(owner))).andReturn().getResponse().getStatus();
                };
                futures.add(executor.submit(makePrimary));
            }
            start.countDown();
            for (Future<Integer> future : futures) {
                statuses.add(future.get());
            }
        } finally {
            executor.shutdownNow();
        }

        assertThat(statuses).containsOnly(200);
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from digital_cards where owner_user_id = ? and is_primary", Integer.class, owner.id()))
                .isEqualTo(1);
    }
}
