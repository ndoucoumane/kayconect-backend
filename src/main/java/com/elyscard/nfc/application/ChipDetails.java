package com.elyscard.nfc.application;

import com.elyscard.nfc.domain.NfcChip;
import com.elyscard.nfc.domain.NfcChipEvent;
import java.util.List;

/**
 * Puce et son historique (vide pour une liste).
 */
public record ChipDetails(NfcChip chip, List<NfcChipEvent> history) {
}
