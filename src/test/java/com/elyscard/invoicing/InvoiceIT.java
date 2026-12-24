package com.elyscard.invoicing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.elyscard.authorization.OrganizationRole;
import com.elyscard.identity.PlatformRole;
import com.elyscard.identity.UserSummary;
import com.elyscard.subscriptions.application.PaymentView;
import com.elyscard.subscriptions.domain.BillingPeriod;
import com.elyscard.support.ApiIntegrationTest;
import java.util.UUID;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class InvoiceIT extends ApiIntegrationTest {

    @Test
    void eachPaidOrderIsInvoicedOnceWithConsecutiveNumbersAndAPdf() throws Exception {
        UserSummary user = createProUser();
        JsonNode first = onlyInvoice(user);
        assertThat(first.get("number").asText()).matches("KC-\\d{4}-\\d{6}");
        assertThat(first.get("totalAmount").asLong()).isEqualTo(14900);
        assertThat(first.get("netAmount").asLong()).isEqualTo(14900);
        assertThat(first.get("taxAmount").asLong()).isZero();
        assertThat(first.at("/seller/name").asText()).isEqualTo("ElysCard");
        assertThat(first.at("/customer/name").asText()).isEqualTo("Awa Diop");
        assertThat(first.get("sourceType").asText()).isEqualTo("SUBSCRIPTION_PAYMENT");

        String invoiceId = first.get("id").asText();
        mockMvc.perform(get("/api/v1/invoices/{id}", invoiceId).with(as(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lines.length()").value(1))
                .andExpect(jsonPath("$.lines[0].amount").value(14900))
                .andExpect(jsonPath("$.lines[0].description").value(startsWith(
                        "Abonnement ElysCard Pro (annuel) du ")));
        mockMvc.perform(get("/api/v1/subscriptions/me/payments").with(as(user)))
                .andExpect(jsonPath("$.content[0].invoiceId").value(invoiceId));

        byte[] pdf = mockMvc.perform(get("/api/v1/invoices/{id}/pdf", invoiceId).with(as(user)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PDF_VALUE))
                .andExpect(header().string("Content-Disposition", containsString(
                        first.get("number").asText() + ".pdf")))
                .andReturn().getResponse().getContentAsByteArray();
        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertThat(new PDFTextStripper().getText(document))
                    .contains("FACTURE " + first.get("number").asText(), "Awa Diop", "Total TTC : 14 900 XOF");
        }

        PaymentView change = runAs(user,
                () -> subscriptionService.checkout(null, "ELITE", BillingPeriod.YEARLY, null, null));
        confirmAsAdmin(change);
        JsonNode second = readJson(mockMvc.perform(get("/api/v1/invoices").with(as(user)))
                .andReturn().getResponse().getContentAsString()).at("/content/0");
        assertThat(sequence(second)).isEqualTo(sequence(first) + 1);
        JsonNode detail = readJson(mockMvc.perform(get("/api/v1/invoices/{id}", second.get("id").asText()).with(as(user)))
                .andReturn().getResponse().getContentAsString());
        assertThat(detail.get("lines")).hasSize(2);
        assertThat(detail.at("/lines/1/amount").asLong()).isEqualTo(-change.payment().getCredit()).isNegative();
        assertThat(detail.get("totalAmount").asLong()).isEqualTo(change.payment().getAmount());

        PaymentView downgrade = runAs(user,
                () -> subscriptionService.checkout(null, "BASIC", BillingPeriod.YEARLY, null, null));
        assertThat(downgrade.payment().getAmount()).as("crédit supérieur au prix : effet immédiat").isZero();
        assertThat(downgrade.payment().getInvoiceId()).isNull();
        mockMvc.perform(get("/api/v1/invoices").with(as(user))).andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void invoicesAreVisibleToTheirCustomerOnly() throws Exception {
        UserSummary user = createProUser();
        String invoiceId = onlyInvoice(user).get("id").asText();
        UserSummary other = createActiveUser();
        mockMvc.perform(get("/api/v1/invoices/{id}", invoiceId).with(as(other))).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/invoices/{id}/pdf", invoiceId).with(as(other))).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/invoices").with(as(other))).andExpect(jsonPath("$.totalElements").value(0));

        UserSummary owner = createActiveUser();
        UserSummary admin = createActiveUser();
        UUID organizationId = createOrganization(owner);
        addMember(owner, organizationId, admin, OrganizationRole.ORGANIZATION_ADMIN);
        JsonNode organizationInvoices = readJson(mockMvc.perform(get("/api/v1/invoices")
                        .param("organizationId", organizationId.toString()).with(as(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].organizationId").value(organizationId.toString()))
                .andExpect(jsonPath("$.content[0].totalAmount").value(50000))
                .andReturn().getResponse().getContentAsString());
        String organizationInvoiceId = organizationInvoices.at("/content/0/id").asText();
        mockMvc.perform(get("/api/v1/invoices").param("organizationId", organizationId.toString()).with(as(admin)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/invoices/{id}", organizationInvoiceId).with(as(admin)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/invoices/{id}", organizationInvoiceId).with(as(owner)))
                .andExpect(jsonPath("$.lines[0].quantity").value(20))
                .andExpect(jsonPath("$.lines[0].unitAmount").value(2500));

        UserSummary platformAdmin = userService.changePlatformRole(createActiveUser().id(), PlatformRole.SUPER_ADMIN);
        String number = organizationInvoices.at("/content/0/number").asText();
        mockMvc.perform(get("/api/v1/platform/invoices").param("number", number).with(as(platformAdmin)))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(organizationInvoiceId));
        mockMvc.perform(get("/api/v1/platform/invoices").with(as(owner))).andExpect(status().isForbidden());
    }

    private JsonNode onlyInvoice(UserSummary user) throws Exception {
        JsonNode page = readJson(mockMvc.perform(get("/api/v1/invoices").with(as(user)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        assertThat(page.get("totalElements").asLong()).isEqualTo(1);
        return page.at("/content/0");
    }

    private void confirmAsAdmin(PaymentView payment) throws Exception {
        UserSummary admin = userService.changePlatformRole(createActiveUser().id(), PlatformRole.SUPER_ADMIN);
        runAs(admin, () -> paymentAdminService.confirm(payment.payment().getId(), null));
    }

    private static long sequence(JsonNode invoice) {
        String number = invoice.get("number").asText();
        return Long.parseLong(number.substring(number.lastIndexOf('-') + 1));
    }
}
