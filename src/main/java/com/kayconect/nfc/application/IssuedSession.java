package com.kayconect.nfc.application;

import com.kayconect.nfc.domain.NfcAssociationSession;

/**
 * Session créée : le jeton n'est communiqué qu'une fois ; le message NDEF est prêt à écrire.
 *
 * @param ndefMessageHex bloc TLV NDEF (enregistrement URI) en hexadécimal
 */
public record IssuedSession(NfcAssociationSession session, String token, String ndefMessageHex) {
}
