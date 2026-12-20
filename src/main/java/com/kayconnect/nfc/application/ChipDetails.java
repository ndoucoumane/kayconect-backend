package com.kayconnect.nfc.application;

import com.kayconnect.nfc.domain.NfcChip;
import com.kayconnect.nfc.domain.NfcChipEvent;
import java.util.List;

/**
 * Puce et son historique (vide pour une liste).
 */
public record ChipDetails(NfcChip chip, List<NfcChipEvent> history) {
}
