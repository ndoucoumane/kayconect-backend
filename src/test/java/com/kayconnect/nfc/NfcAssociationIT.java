package com.kayconnect.nfc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.nfc.domain.NdefUriMessage;
import java.net.URI;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * Association d'une puce autonome par session sécurisée : URL NDEF, unicité, sécurité de la session.
 */
class NfcAssociationIT extends NfcTestSupport {

    @Test
    void aSessionProvidesThePermanentUrlToWriteAndTheConfirmationAssociatesTheChip() throws Exception {
        UserSummary owner = createActiveUser();
        JsonNode card = personalCard(owner);
        JsonNode session = session(owner, body("purpose", "ASSOCIATE", "digitalCardId", id(card)));

        String ndefUrl = card.get("permanentUrl").asText() + "?src=nfc";
        assertThat(session.get("ndefUrl").asText()).isEqualTo(ndefUrl);
        assertThat(session.get("ndefMessageHex").asText()).isEqualTo(NdefUriMessage.tlvHex(ndefUrl));
        assertThat(session.get("token").asText()).hasSizeGreaterThanOrEqualTo(43);
        assertThat(session.get("compatibleModels").findValuesAsText("model"))
                .containsExactly("NTAG213", "NTAG215", "NTAG216");

        String uid = randomUid();
        JsonNode chip = ok(confirmSession(owner, session, uid.toLowerCase(), "NTAG213"));
        assertThat(chip.get("uid").asText()).isEqualTo(normalized(uid));
        assertThat(chip.get("status").asText()).isEqualTo("ACTIVE");
        assertThat(chip.get("manufacturer").asText()).isEqualTo("NXP");
        assertThat(chip.get("ndefUrl").asText()).isEqualTo(ndefUrl);
        assertThat(chip.has("physicalCardId")).isFalse();
        assertThat(chip.at("/history/0/type").asText()).isEqualTo("ASSOCIATED");
        assertThat(chip.at("/history/0/actorId").asText()).isEqualTo(owner.id().toString());

        mockMvc.perform(get("/api/v1/nfc/chips").param("digitalCardId", id(card)).with(as(owner)))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].history").doesNotExist());

        URI written = URI.create(ndefUrl);
        mockMvc.perform(get(written.getPath()).param("src", "nfc"))
                .andExpect(status().isFound())
                .andExpect(header().exists("Location"));
    }

    @Test
    void aChipIsActiveOnOnlyOneCardAndASessionIsUsedOnce() throws Exception {
        UserSummary owner = createActiveUser();
        JsonNode card = personalCard(owner);
        String uid = randomUid();
        JsonNode session = session(owner, body("purpose", "ASSOCIATE", "digitalCardId", id(card)));
        ok(confirmSession(owner, session, uid, "NTAG215"));

        confirmSession(owner, session, randomUid(), "NTAG215").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("NFC_SESSION_USED"));

        UserSummary other = createActiveUser();
        JsonNode otherCard = personalCard(other);
        JsonNode otherSession = session(other, body("purpose", "ASSOCIATE", "digitalCardId", id(otherCard)));
        confirmSession(other, otherSession, uid, "NTAG215").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("NFC_CHIP_ALREADY_ASSOCIATED"));
    }

    @Test
    void sessionsAreBoundToTheirCreatorTokenAndLifetime() throws Exception {
        UserSummary owner = createActiveUser();
        JsonNode card = personalCard(owner);
        UserSummary intruder = createActiveUser();

        sessionRequest(intruder, body("purpose", "ASSOCIATE", "digitalCardId", id(card)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CARD_NOT_FOUND"));

        JsonNode session = session(owner, body("purpose", "ASSOCIATE", "digitalCardId", id(card)));
        confirmSession(intruder, session, randomUid(), "NTAG213").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NFC_SESSION_NOT_FOUND"));
        mockMvc.perform(post("/api/v1/nfc/sessions/{id}/confirm", id(session)).with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("token", "not-the-token", "uid", randomUid(), "model", "NTAG213"))))
                .andExpect(status().isNotFound());
        confirmSession(owner, session, "05:A2:3B:4C:5D:6E:80", "NTAG213").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("NFC_UID_INVALID"));

        JsonNode expiring = session(owner, body("purpose", "ASSOCIATE", "digitalCardId", id(card)));
        clock.advance(Duration.ofMinutes(11));
        confirmSession(owner, expiring, randomUid(), "NTAG213").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("NFC_SESSION_EXPIRED"));
        mockMvc.perform(get("/api/v1/nfc/chips").with(as(owner))).andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(post("/api/v1/nfc/sessions").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void sessionTargetsAreValidated() throws Exception {
        UserSummary owner = createActiveUser();
        JsonNode card = personalCard(owner);
        sessionRequest(owner, body("purpose", "ASSOCIATE")).andExpect(jsonPath("$.code").value("NFC_SESSION_INVALID"));
        sessionRequest(owner, body("purpose", "REPLACE")).andExpect(jsonPath("$.code").value("NFC_SESSION_INVALID"));
        sessionRequest(owner, body("purpose", "REASSOCIATE", "chipId", id(card)))
                .andExpect(jsonPath("$.code").value("NFC_SESSION_INVALID"));

        mockMvc.perform(post("/api/v1/cards/{id}/archive", id(card)).with(as(owner))).andExpect(status().isOk());
        sessionRequest(owner, body("purpose", "ASSOCIATE", "digitalCardId", id(card)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("CARD_ARCHIVED"));
    }
}
