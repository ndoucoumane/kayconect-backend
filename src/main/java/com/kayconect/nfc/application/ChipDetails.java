package com.kayconect.nfc.application;

import com.kayconect.nfc.domain.NfcChip;
import com.kayconect.nfc.domain.NfcChipEvent;
import java.util.List;

/**
 * Puce et son historique (vide pour une liste).
 */
public record ChipDetails(NfcChip chip, List<NfcChipEvent> history) {
}
