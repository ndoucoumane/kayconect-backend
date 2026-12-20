package com.kayconnect.nfc.domain;

import com.kayconnect.common.exception.BusinessRuleException;
import java.util.Locale;

/**
 * Modèle de puce pris en charge, décrit indépendamment du fabricant : longueur de l'UID, préfixe
 * fabricant de l'UID et capacité de la zone NDEF. Prendre en charge une nouvelle puce consiste à
 * ajouter un modèle (et à l'autoriser dans la contrainte de la base).
 */
public enum ChipModel {
    NTAG213("NXP", 7, "04", 144),
    NTAG215("NXP", 7, "04", 504),
    NTAG216("NXP", 7, "04", 888);

    private final String manufacturer;
    private final int uidBytes;
    private final String uidPrefix;
    private final int ndefCapacity;

    ChipModel(String manufacturer, int uidBytes, String uidPrefix, int ndefCapacity) {
        this.manufacturer = manufacturer;
        this.uidBytes = uidBytes;
        this.uidPrefix = uidPrefix;
        this.ndefCapacity = ndefCapacity;
    }

    /**
     * Normalise un UID lu par le téléphone ou le lecteur ({@code 04:A2:...}, {@code 04a2...}) en
     * hexadécimal majuscule et vérifie qu'il correspond au modèle.
     */
    public String normalizeUid(String rawUid) {
        String uid = rawUid == null ? "" : rawUid.replaceAll("[\\s:-]", "").toUpperCase(Locale.ROOT);
        if (uid.length() != uidBytes * 2 || !uid.matches("[0-9A-F]+") || !uid.startsWith(uidPrefix)) {
            throw new BusinessRuleException("NFC_UID_INVALID", "UID invalide pour une puce " + name() + " ("
                    + uidBytes + " octets, préfixe fabricant " + uidPrefix + ").");
        }
        return uid;
    }

    /** Vrai si le message NDEF (TLV compris) tient dans la zone utilisateur de la puce. */
    public boolean fits(byte[] ndefTlv) {
        return ndefTlv.length <= ndefCapacity;
    }

    public String manufacturer() {
        return manufacturer;
    }

    public int ndefCapacity() {
        return ndefCapacity;
    }
}
