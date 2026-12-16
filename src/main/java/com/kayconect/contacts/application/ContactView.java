package com.kayconect.contacts.application;

import com.kayconect.contacts.domain.Contact;
import java.util.List;

public record ContactView(Contact contact, List<String> tags) {
}
