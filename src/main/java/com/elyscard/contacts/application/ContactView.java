package com.elyscard.contacts.application;

import com.elyscard.contacts.domain.Contact;
import java.util.List;

public record ContactView(Contact contact, List<String> tags) {
}
