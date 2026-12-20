package com.kayconnect.contacts.application;

import com.kayconnect.contacts.domain.Contact;
import java.util.List;

public record ContactView(Contact contact, List<String> tags) {
}
