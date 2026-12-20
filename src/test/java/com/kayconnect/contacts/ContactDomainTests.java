package com.kayconnect.contacts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.kayconnect.contacts.domain.Contact;
import com.kayconnect.contacts.domain.ContactCategory;
import com.kayconnect.contacts.domain.ContactDetails;
import com.kayconnect.contacts.domain.ContactTag;
import com.kayconnect.contacts.domain.LeadStatus;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ContactDomainTests {

    @Test
    void normalizesAndAppliesDefaults() {
        Contact contact = Contact.manual(UUID.randomUUID(), null,
                details(" Awa ", null, null, " Awa@Keblink.SN ", null));

        assertThat(contact.getFirstName()).isEqualTo("Awa");
        assertThat(contact.getEmail()).isEqualTo("awa@keblink.sn");
        assertThat(contact.getCategory()).isEqualTo(ContactCategory.PROSPECT);
        assertThat(contact.getLeadStatus()).isEqualTo(LeadStatus.NEW);
        assertThat(contact.isOrganizationContact()).isFalse();
    }

    @Test
    void requiresAnIdentityAndAWayToReachTheContact() {
        assertThatThrownBy(() -> Contact.manual(UUID.randomUUID(), null, details(" ", null, null, "a@b.sn", null)))
                .extracting("code").isEqualTo("CONTACT_IDENTITY_REQUIRED");
        assertThatThrownBy(() -> Contact.manual(UUID.randomUUID(), null, details("Awa", null, null, null, " ")))
                .extracting("code").isEqualTo("CONTACT_UNREACHABLE");
        assertThat(Contact.manual(UUID.randomUUID(), null, details(null, null, "Keblink", null, "+221771234567"))
                .getCompany()).isEqualTo("Keblink");
    }

    @Test
    void tagsAreNormalized() {
        assertThat(ContactTag.normalize("  Salon   Dakar ")).isEqualTo("salon dakar");
    }

    private static ContactDetails details(String firstName, String lastName, String company, String email, String phone) {
        return new ContactDetails(firstName, lastName, company, null, email, phone, null, null, null, null, null, null, null);
    }
}
