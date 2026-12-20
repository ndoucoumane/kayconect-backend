package com.kayconnect.nfc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.physicalcards.PhysicalCardTestSupport;
import java.security.SecureRandom;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

abstract class NfcTestSupport extends PhysicalCardTestSupport {

    private static final SecureRandom RANDOM = new SecureRandom();

    /** UID NXP aléatoire (7 octets, préfixe 04), au format lu par un téléphone ({@code 04:A2:...}). */
    protected static String randomUid() {
        byte[] bytes = new byte[6];
        RANDOM.nextBytes(bytes);
        return ("04" + HexFormat.of().withUpperCase().formatHex(bytes)).replaceAll("(..)(?!$)", "$1:");
    }

    protected static String normalized(String uid) {
        return uid.replace(":", "");
    }

    protected ResultActions sessionRequest(UserSummary actor, Map<String, Object> body) throws Exception {
        return mockMvc.perform(post("/api/v1/nfc/sessions").with(as(actor)).contentType(MediaType.APPLICATION_JSON)
                .content(json(body)));
    }

    protected JsonNode session(UserSummary actor, Map<String, Object> body) throws Exception {
        return created(sessionRequest(actor, body));
    }

    protected ResultActions confirmSession(UserSummary actor, JsonNode session, String uid, String model)
            throws Exception {
        return mockMvc.perform(post("/api/v1/nfc/sessions/{id}/confirm", session.get("id").asText()).with(as(actor))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("token", session.get("token").asText(), "uid", uid, "model", model))));
    }

    /** Puce autonome associée à la carte par son propriétaire. */
    protected JsonNode standaloneChip(UserSummary owner, JsonNode card, String uid) throws Exception {
        JsonNode session = session(owner, Map.of("purpose", "ASSOCIATE", "digitalCardId", card.get("id").asText()));
        return ok(confirmSession(owner, session, uid, "NTAG213"));
    }

    /** Cartes physiques payées de la commande ({@code technology} NFC pour un support de test). */
    protected JsonNode paidPhysicalCards(UserSummary admin, UserSummary customer, JsonNode card, int quantity)
            throws Exception {
        String product = stockedProduct(admin, 10000, quantity);
        JsonNode order = order(customer, pickupOrder(List.of(item(product, quantity, card))));
        return ok(confirmRequest(admin, order)).get("physicalCards");
    }

    protected static Map<String, Object> body(Object... keyValues) {
        Map<String, Object> body = new HashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            body.put((String) keyValues[i], keyValues[i + 1]);
        }
        return body;
    }

    protected static String id(JsonNode node) {
        return node.get("id").asText();
    }
}
