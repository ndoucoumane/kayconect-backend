package com.kayconnect.nfc.infrastructure;

import com.kayconnect.nfc.domain.NfcChipEvent;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NfcChipEventRepository extends JpaRepository<NfcChipEvent, UUID> {

    List<NfcChipEvent> findByChipIdOrderBySequenceAsc(UUID chipId);
}
