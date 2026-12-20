package com.kayconnect.nfc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.nfc.domain.ChipModel;
import com.kayconnect.nfc.domain.NdefUriMessage;
import org.junit.jupiter.api.Test;

class NfcDomainTests {

    @Test
    void theNdefMessageIsASingleUriRecordWithAnAbbreviatedPrefix() {
        // 03 (TLV NDEF), longueur, D1 (MB ME SR TNF=1), 01, longueur charge utile, 55 ("U"), 04 ("https://"), "a.co/p", FE
        assertThat(NdefUriMessage.tlvHex("https://a.co/p")).isEqualTo("030BD101075504612E636F2F70FE");
        assertThat(NdefUriMessage.tlvHex("https://www.a.co")).isEqualTo("0309D101055502612E636FFE");
        assertThat(NdefUriMessage.tlvHex("http://a.co")).isEqualTo("0309D101055503612E636FFE");
    }

    @Test
    void longMessagesUseTheThreeByteTlvLength() {
        byte[] tlv = NdefUriMessage.tlv("https://kayconnect.com/p/" + "x".repeat(300));
        assertThat(tlv[0]).isEqualTo((byte) 0x03);
        assertThat(tlv[1]).isEqualTo((byte) 0xFF);
        assertThat(((tlv[2] & 0xFF) << 8) | (tlv[3] & 0xFF)).isEqualTo(tlv.length - 5);
        assertThat(tlv[4] & 0x10).as("enregistrement long").isZero();
        assertThat(tlv[tlv.length - 1]).isEqualTo((byte) 0xFE);
    }

    @Test
    void capacityDependsOnTheChipModel() {
        byte[] permanentUrl = NdefUriMessage.tlv("https://kayconnect.com/p/AbCdEfGh2345?src=nfc");
        assertThat(ChipModel.NTAG213.fits(permanentUrl)).isTrue();
        byte[] tooLong = NdefUriMessage.tlv("https://kayconnect.com/p/" + "x".repeat(200));
        assertThat(ChipModel.NTAG213.fits(tooLong)).isFalse();
        assertThat(ChipModel.NTAG215.fits(tooLong)).isTrue();
        assertThat(ChipModel.NTAG216.manufacturer()).isEqualTo("NXP");
    }

    @Test
    void uidsAreNormalizedAndCheckedAgainstTheModel() {
        assertThat(ChipModel.NTAG215.normalizeUid("04:a2:3b:4c:5d:6e:80")).isEqualTo("04A23B4C5D6E80");
        assertThat(ChipModel.NTAG215.normalizeUid("04 A2 3B 4C 5D 6E 80")).isEqualTo("04A23B4C5D6E80");
        assertThatThrownBy(() -> ChipModel.NTAG213.normalizeUid("05A23B4C5D6E80"))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("04");
        assertThatThrownBy(() -> ChipModel.NTAG213.normalizeUid("04A23B4C")).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> ChipModel.NTAG213.normalizeUid("04A23B4C5D6EZZ")).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> ChipModel.NTAG213.normalizeUid(null)).isInstanceOf(BusinessRuleException.class);
    }
}
