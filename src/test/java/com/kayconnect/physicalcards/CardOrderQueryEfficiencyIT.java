package com.kayconnect.physicalcards;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.UserSummary;
import jakarta.persistence.EntityManagerFactory;
import java.util.List;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Prévention des requêtes N+1 : les listes de commandes et de cartes physiques ne chargent ni lignes ni
 * suivi, quel que soit leur nombre.
 */
class CardOrderQueryEfficiencyIT extends PhysicalCardTestSupport {

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Test
    void listingOrdersAndPhysicalCardsUsesAConstantNumberOfQueries() throws Exception {
        UserSummary admin = superAdmin();
        String product = stockedProduct(admin, 5000, 50);
        UserSummary few = customerWithPaidOrders(admin, product, 1);
        UserSummary many = customerWithPaidOrders(admin, product, 6);

        assertThat(countQueries(() -> mockMvc.perform(get("/api/v1/card-orders").with(as(many)))
                .andExpect(status().isOk())))
                .isEqualTo(countQueries(() -> mockMvc.perform(get("/api/v1/card-orders").with(as(few)))
                        .andExpect(status().isOk())));
        assertThat(countQueries(() -> mockMvc.perform(get("/api/v1/physical-cards").with(as(many)))
                .andExpect(status().isOk())))
                .isEqualTo(countQueries(() -> mockMvc.perform(get("/api/v1/physical-cards").with(as(few)))
                        .andExpect(status().isOk())));
    }

    private UserSummary customerWithPaidOrders(UserSummary admin, String product, int orders) throws Exception {
        UserSummary customer = createActiveUser();
        JsonNode card = personalCard(customer);
        for (int i = 0; i < orders; i++) {
            ok(confirmRequest(admin, order(customer, pickupOrder(List.of(item(product, 2, card))))));
        }
        return customer;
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
