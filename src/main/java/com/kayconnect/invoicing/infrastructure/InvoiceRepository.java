package com.kayconnect.invoicing.infrastructure;

import com.kayconnect.invoicing.domain.Invoice;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InvoiceRepository extends JpaRepository<Invoice, UUID> {

    Optional<Invoice> findBySourceTypeAndSourceId(String sourceType, UUID sourceId);

    Page<Invoice> findByUserId(UUID userId, Pageable pageable);

    Page<Invoice> findByOrganizationId(UUID organizationId, Pageable pageable);

    @Query("select i from Invoice i where (:number is null or i.number = :number)")
    Page<Invoice> search(@Param("number") String number, Pageable pageable);

    /**
     * Numéro suivant de l'année dans la série ({@code INVOICE} ou {@code CREDIT_NOTE}), attribué dans la transaction d'émission : une émission annulée
     * libère son numéro avec elle, la séquence reste donc sans trou.
     */
    @Query(value = """
            insert into invoice_sequences (series, year, last_number) values (:series, :year, 1)
            on conflict (series, year) do update set last_number = invoice_sequences.last_number + 1
            returning last_number
            """, nativeQuery = true)
    long nextNumber(@Param("series") String series, @Param("year") int year);

    /** Verrouille la facture : ses avoirs sont émis l'un après l'autre. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invoice i where i.id = :id")
    Optional<Invoice> findLockedById(@Param("id") UUID id);

    @Query("select coalesce(sum(i.totalAmount), 0) from Invoice i where i.creditedInvoiceId = :invoiceId")
    long sumCredited(@Param("invoiceId") UUID invoiceId);
}
