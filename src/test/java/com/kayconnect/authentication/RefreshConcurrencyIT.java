package com.kayconnect.authentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.support.ApiIntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.http.MediaType;

/**
 * Le même refresh token présenté deux fois simultanément : la rotation est sérialisée, un seul
 * échange réussit et le second est traité comme une réutilisation (session révoquée).
 */
class RefreshConcurrencyIT extends ApiIntegrationTest {

    @RepeatedTest(3)
    void concurrentUseOfOneRefreshTokenNeverYieldsTwoValidSessions() throws Exception {
        JsonNode tokens = login(registerVerified().email(), PASSWORD);
        String refreshToken = tokens.get("refreshToken").asText();
        CountDownLatch start = new CountDownLatch(1);
        Callable<String> refresh = () -> {
            start.await();
            return mockMvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                            .content(json(Map.of("refreshToken", refreshToken))))
                    .andReturn().getResponse().getStatus() + "";
        };

        ExecutorService executor = Executors.newFixedThreadPool(2);
        List<String> statuses = new ArrayList<>();
        try {
            List<Future<String>> futures = List.of(executor.submit(refresh), executor.submit(refresh));
            start.countDown();
            for (Future<String> future : futures) {
                statuses.add(future.get());
            }
        } finally {
            executor.shutdownNow();
        }

        assertThat(statuses).containsExactlyInAnyOrder("200", "401");
    }
}
