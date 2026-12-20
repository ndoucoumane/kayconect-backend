package com.kayconnect.nfc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.identity.UserSummary;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * Cartes physiques NFC, réassociation contrôlée, désactivation, remplacement, atelier et organisations.
 */
class NfcLifecycleIT extends NfcTestSupport {

    @Test
    void aPhysicalCardChipIsBoundToItsDigitalCard() throws Exception {
        UserSummary admin = superAdmin();
        UserSummary owner = createActiveUser();
        JsonNode card = personalCard(owner);
        JsonNode physicalCard = paidPhysicalCards(admin, owner, card, 1).get(0);

        JsonNode session = session(owner, body("purpose", "ASSOCIATE", "physicalCardId", id(physicalCard)));
        assertThat(session.get("ndefUrl").asText()).isEqualTo(physicalCard.get("encodedUrl").asText() + "?src=nfc");
        JsonNode chip = ok(confirmSession(owner, session, randomUid(), "NTAG216"));
        assertThat(chip.get("physicalCardId").asText()).isEqualTo(id(physicalCard));
        assertThat(chip.get("digitalCardId").asText()).isEqualTo(id(card));

        sessionRequest(owner, body("purpose", "ASSOCIATE", "physicalCardId", id(physicalCard)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("NFC_PHYSICAL_CARD_HAS_CHIP"));
        sessionRequest(owner, body("purpose", "REASSOCIATE", "chipId", id(chip), "digitalCardId", id(card)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("NFC_CHIP_BOUND_TO_PHYSICAL_CARD"));
        sessionRequest(createActiveUser(), body("purpose", "ASSOCIATE", "physicalCardId", id(physicalCard)))
                .andExpect(status().isNotFound());
    }

    @Test
    void aQrOnlyPhysicalCardHasNoChip() throws Exception {
        UserSummary admin = superAdmin();
        restock(admin, "PVC_QR", 1).andExpect(status().isCreated());
        UserSummary owner = createActiveUser();
        JsonNode card = personalCard(owner);
        JsonNode order = order(owner, pickupOrder(List.of(item("PVC_QR", 1, card))));
        JsonNode physicalCard = ok(confirmRequest(admin, order)).get("physicalCards").get(0);
        assertThat(physicalCard.get("technology").asText()).isEqualTo("QR_ONLY");

        sessionRequest(owner, body("purpose", "ASSOCIATE", "physicalCardId", id(physicalCard)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PHYSICAL_CARD_WITHOUT_NFC"));
    }

    @Test
    void aStandaloneChipIsReassociatedAfterRewritingWithFullHistory() throws Exception {
        UserSummary owner = createProUser();
        JsonNode first = personalCard(owner);
        JsonNode second = personalCard(owner);
        String uid = randomUid();
        JsonNode chip = standaloneChip(owner, first, uid);

        JsonNode wrongChip = session(owner, body("purpose", "REASSOCIATE", "chipId", id(chip), "digitalCardId", id(second)));
        confirmSession(owner, wrongChip, randomUid(), "NTAG213").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("NFC_UID_MISMATCH"));

        JsonNode session = session(owner, body("purpose", "REASSOCIATE", "chipId", id(chip), "digitalCardId", id(second)));
        assertThat(session.get("ndefUrl").asText()).isEqualTo(second.get("permanentUrl").asText() + "?src=nfc");
        JsonNode moved = ok(confirmSession(owner, session, uid, "NTAG213"));
        assertThat(moved.get("id").asText()).isEqualTo(id(chip));
        assertThat(moved.get("digitalCardId").asText()).isEqualTo(id(second));
        assertThat(moved.get("history").findValuesAsText("type")).containsExactly("ASSOCIATED", "REASSOCIATED");
        assertThat(moved.at("/history/0/digitalCardId").asText()).isEqualTo(id(first));

        sessionRequest(owner, body("purpose", "REASSOCIATE", "chipId", id(chip), "digitalCardId", id(second)))
                .andExpect(status().isCreated());
        UserSummary other = createActiveUser();
        sessionRequest(owner, body("purpose", "REASSOCIATE", "chipId", id(chip), "digitalCardId",
                id(personalCard(other)))).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/nfc/chips/{id}", id(chip)).with(as(other))).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NFC_CHIP_NOT_FOUND"));
    }

    @Test
    void aLostChipIsDeactivatedThenReplacedByANewChipOnTheSameCard() throws Exception {
        UserSummary admin = superAdmin();
        UserSummary owner = createActiveUser();
        JsonNode card = personalCard(owner);
        JsonNode physicalCard = paidPhysicalCards(admin, owner, card, 1).get(0);
        JsonNode chip = ok(confirmSession(owner, session(owner, body("purpose", "ASSOCIATE", "physicalCardId",
                id(physicalCard))), randomUid(), "NTAG213"));

        JsonNode deactivated = ok(mockMvc.perform(post("/api/v1/nfc/chips/{id}/deactivate", id(chip)).with(as(owner))
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("reason", "Carte perdue")))));
        assertThat(deactivated.get("status").asText()).isEqualTo("DEACTIVATED");
        assertThat(deactivated.at("/history/1/note").asText()).isEqualTo("Carte perdue");
        mockMvc.perform(post("/api/v1/nfc/chips/{id}/deactivate", id(chip)).with(as(owner)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("NFC_CHIP_NOT_ACTIVE"));

        JsonNode session = session(owner, body("purpose", "REPLACE", "chipId", id(chip)));
        assertThat(session.get("physicalCardId").asText()).isEqualTo(id(physicalCard));
        confirmSession(owner, session, chip.get("uid").asText(), "NTAG213")
                .andExpect(jsonPath("$.code").value("NFC_SAME_CHIP"));
        JsonNode retry = session(owner, body("purpose", "REPLACE", "chipId", id(chip)));
        JsonNode replacement = ok(confirmSession(owner, retry, randomUid(), "NTAG215"));

        assertThat(replacement.get("status").asText()).isEqualTo("ACTIVE");
        assertThat(replacement.get("physicalCardId").asText()).isEqualTo(id(physicalCard));
        assertThat(replacement.at("/history/0/relatedChipId").asText()).isEqualTo(id(chip));
        JsonNode old = ok(mockMvc.perform(get("/api/v1/nfc/chips/{id}", id(chip)).with(as(owner))));
        assertThat(old.get("status").asText()).isEqualTo("REPLACED");
        assertThat(old.get("replacedBy").asText()).isEqualTo(id(replacement));
        assertThat(old.get("history").findValuesAsText("type")).containsExactly("ASSOCIATED", "DEACTIVATED", "REPLACED");
        sessionRequest(owner, body("purpose", "REPLACE", "chipId", id(chip)))
                .andExpect(jsonPath("$.code").value("NFC_CHIP_ALREADY_REPLACED"));

        standaloneChip(owner, card, chip.get("uid").asText());
    }

    @Test
    void theWorkshopAssociatesAndReplacesPhysicalCardChips() throws Exception {
        UserSummary admin = superAdmin();
        UserSummary owner = createActiveUser();
        JsonNode card = personalCard(owner);
        JsonNode physicalCards = paidPhysicalCards(admin, owner, card, 2);
        String uid = randomUid();

        mockMvc.perform(post("/api/v1/platform/nfc/chips").with(as(owner)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("physicalCardId", id(physicalCards.get(0)), "uid", uid, "model", "NTAG213"))))
                .andExpect(status().isForbidden());
        JsonNode chip = created(mockMvc.perform(post("/api/v1/platform/nfc/chips").with(as(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("physicalCardId", id(physicalCards.get(0)), "uid", uid, "model", "NTAG213")))));
        assertThat(chip.at("/history/0/actorId").asText()).isEqualTo(admin.id().toString());
        mockMvc.perform(post("/api/v1/platform/nfc/chips").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("physicalCardId", id(physicalCards.get(1)), "uid", uid, "model", "NTAG213"))))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/v1/platform/nfc/chips").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("physicalCardId", id(physicalCards.get(1)), "uid", randomUid(),
                                "model", "NTAG213", "replacesChipId", id(chip)))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("NFC_CHIP_NOT_ON_PHYSICAL_CARD"));
        JsonNode replacement = created(mockMvc.perform(post("/api/v1/platform/nfc/chips").with(as(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("physicalCardId", id(physicalCards.get(0)), "uid", randomUid(), "model", "NTAG216",
                        "replacesChipId", id(chip))))));
        assertThat(replacement.at("/history/0/note").asText()).isEqualTo("Atelier KayConnect");

        mockMvc.perform(get("/api/v1/platform/nfc/chips").param("uid", uid.toLowerCase()).with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("REPLACED"));
        mockMvc.perform(get("/api/v1/nfc/chips").with(as(owner))).andExpect(jsonPath("$.totalElements").value(2));
        mockMvc.perform(post("/api/v1/platform/nfc/chips").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("physicalCardId", UUID.randomUUID(), "uid", randomUid(), "model", "NTAG213"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void organizationChipsRequireCardManagement() throws Exception {
        UserSummary owner = createActiveUser();
        UUID organizationId = createOrganization(owner);
        JsonNode card = organizationCard(owner, organizationId);
        UserSummary member = createActiveUser();
        addMember(owner, organizationId, member, OrganizationRole.MEMBER);

        sessionRequest(member, body("purpose", "ASSOCIATE", "digitalCardId", id(card)))
                .andExpect(status().isForbidden());
        JsonNode chip = standaloneChip(owner, card, randomUid());
        assertThat(chip.get("organizationId").asText()).isEqualTo(organizationId.toString());

        mockMvc.perform(get("/api/v1/nfc/chips").param("organizationId", organizationId.toString()).with(as(owner)))
                .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(get("/api/v1/nfc/chips").with(as(owner))).andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(get("/api/v1/nfc/chips").param("organizationId", organizationId.toString()).with(as(member)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/nfc/chips/{id}/deactivate", id(chip)).with(as(member)))
                .andExpect(status().isForbidden());
    }
}
