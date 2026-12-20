package com.kayconnect.notifications;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.physicalcards.PhysicalCardTestSupport;

abstract class NotificationTestSupport extends PhysicalCardTestSupport {

    protected static final String OPS = "ops@kayconnect.test";

    /** Notifications reçues par l'adresse (journal), plus récentes d'abord. */
    protected JsonNode notificationsTo(UserSummary admin, String recipient) throws Exception {
        return ok(mockMvc.perform(get("/api/v1/platform/notifications").param("recipient", recipient)
                .with(as(admin)))).get("content");
    }

    protected JsonNode notificationDetail(UserSummary admin, JsonNode notification) throws Exception {
        return ok(mockMvc.perform(get("/api/v1/platform/notifications/{id}", notification.get("id").asText())
                .with(as(admin))));
    }
}
