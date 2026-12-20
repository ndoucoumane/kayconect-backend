package com.elyscard.invoicing;

import java.util.UUID;

public record IssuedInvoice(UUID id, String number) {
}
