package com.kayconnect.nfc.application;

import com.kayconnect.audit.AuditLog;
import com.kayconnect.authorization.AuthorizationService;
import com.kayconnect.authorization.Permission;
import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.common.exception.ConflictException;
import com.kayconnect.common.exception.ResourceNotFoundException;
import com.kayconnect.common.security.SecureTokens;
import com.kayconnect.nfc.domain.ChipEventType;
import com.kayconnect.nfc.domain.ChipModel;
import com.kayconnect.nfc.domain.ChipStatus;
import com.kayconnect.nfc.domain.ChipTarget;
import com.kayconnect.nfc.domain.NdefUriMessage;
import com.kayconnect.nfc.domain.NfcAssociationSession;
import com.kayconnect.nfc.domain.NfcChip;
import com.kayconnect.nfc.domain.NfcChipEvent;
import com.kayconnect.nfc.domain.SessionPurpose;
import com.kayconnect.nfc.infrastructure.NfcAssociationSessionRepository;
import com.kayconnect.nfc.infrastructure.NfcChipEventRepository;
import com.kayconnect.nfc.infrastructure.NfcChipRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Association des puces NFC aux cartes numériques.
 *
 * <p>Côté client, en deux temps : une session fournit l'URL NDEF à écrire, puis l'application confirme
 * avec le jeton de la session et l'UID lu. L'UID identifie la puce, il n'autorise rien : seul
 * l'utilisateur authentifié qui a ouvert la session, et qui gère toujours la carte, peut la confirmer.
 * L'atelier KayConnect (SUPER_ADMIN) associe directement les puces des cartes physiques qu'il fabrique.
 */
@Service
@Transactional(readOnly = true)
public class NfcChipService {

    private final NfcChipRepository chipRepository;
    private final NfcChipEventRepository eventRepository;
    private final NfcAssociationSessionRepository sessionRepository;
    private final ChipTargets targets;
    private final AuthorizationService authorizationService;
    private final NfcProperties properties;
    private final Clock clock;
    private final AuditLog auditLog;

    NfcChipService(NfcChipRepository chipRepository, NfcChipEventRepository eventRepository,
            NfcAssociationSessionRepository sessionRepository, ChipTargets targets,
            AuthorizationService authorizationService, NfcProperties properties, Clock clock, AuditLog auditLog) {
        this.auditLog = auditLog;
        this.chipRepository = chipRepository;
        this.eventRepository = eventRepository;
        this.sessionRepository = sessionRepository;
        this.targets = targets;
        this.authorizationService = authorizationService;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * @param digitalCardId  carte numérique visée (nouvelle puce autonome, ou réassociation)
     * @param physicalCardId carte physique NFC (nouvelle puce intégrée)
     * @param chipId         puce réassociée ou remplacée
     */
    public record SessionCommand(SessionPurpose purpose, UUID digitalCardId, UUID physicalCardId, UUID chipId) {
    }

    /** Ouvre une session d'association : la cible est vérifiée dès maintenant, puis à la confirmation. */
    @Transactional
    public IssuedSession openSession(SessionCommand command) {
        UUID userId = authorizationService.personalContext().userId();
        ChipTarget target = switch (command.purpose()) {
            case ASSOCIATE -> associationTarget(command);
            case REASSOCIATE -> reassociationTarget(command);
            case REPLACE -> replacementTarget(requireChipId(command));
        };
        String token = SecureTokens.generate();
        NfcAssociationSession session = sessionRepository.saveAndFlush(new NfcAssociationSession(
                SecureTokens.hash(token), command.purpose(), userId, target,
                command.purpose() == SessionPurpose.ASSOCIATE ? null : command.chipId(),
                now().plus(properties.sessionTtl())));
        return new IssuedSession(session, token, NdefUriMessage.tlvHex(target.ndefUrl()));
    }

    /**
     * Confirme l'écriture de la puce. Les droits sur la carte sont vérifiés de nouveau.
     *
     * @param rawUid UID lu sur la puce écrite
     */
    @Transactional
    public ChipDetails confirm(UUID sessionId, String token, String rawUid, ChipModel model) {
        UUID userId = authorizationService.personalContext().userId();
        NfcAssociationSession session = sessionRepository.findLockedById(sessionId)
                .filter(found -> found.getUserId().equals(userId))
                .filter(found -> SecureTokens.matches(found.getTokenHash(), SecureTokens.hash(token)))
                .orElseThrow(() -> new ResourceNotFoundException("NFC_SESSION_NOT_FOUND",
                        "Session d'association introuvable."));
        Instant now = now();
        session.consume(now);
        sessionRepository.save(session);
        String uid = model.normalizeUid(rawUid);
        NfcChip chip = switch (session.getPurpose()) {
            case ASSOCIATE -> associate(session.getPhysicalCardId() != null
                    ? targets.physicalCard(session.getPhysicalCardId())
                    : targets.standalone(session.getDigitalCardId()), uid, model, userId, now);
            case REASSOCIATE -> reassociate(session.getChipId(), targets.standalone(session.getDigitalCardId()), uid,
                    userId, now);
            case REPLACE -> replace(session.getChipId(), uid, model, userId, null, now);
        };
        return details(chip);
    }

    /**
     * Atelier KayConnect : associe directement la puce d'une carte physique NFC, ou remplace sa puce.
     */
    @Transactional
    public ChipDetails associateInWorkshop(UUID physicalCardId, String rawUid, ChipModel model, UUID replacesChipId) {
        UUID adminId = authorizationService.platformContext().userId();
        String uid = model.normalizeUid(rawUid);
        Instant now = now();
        if (replacesChipId != null) {
            NfcChip replaced = chipRepository.findById(replacesChipId).orElseThrow(NfcChipService::chipNotFound);
            if (!physicalCardId.equals(replaced.getPhysicalCardId())) {
                throw new BusinessRuleException("NFC_CHIP_NOT_ON_PHYSICAL_CARD",
                        "La puce remplacée n'appartient pas à cette carte physique.");
            }
            NfcChip replacement = replace(replacesChipId, uid, model, adminId, "Atelier KayConnect", now);
            auditLog.record("NFC_CHIP_WORKSHOP_REPLACED", "NFC_CHIP", replacement.getId(), replacement.getOrganizationId(),
                    AuditLog.details("uid", uid, "physicalCardId", physicalCardId, "replacedChipId", replacesChipId));
            return details(replacement);
        }
        NfcChip chip = associate(targets.physicalCardForWorkshop(physicalCardId), uid, model, adminId, now);
        auditLog.record("NFC_CHIP_WORKSHOP_ASSOCIATED", "NFC_CHIP", chip.getId(), chip.getOrganizationId(),
                AuditLog.details("uid", uid, "physicalCardId", physicalCardId));
        return details(chip);
    }

    /** Puce perdue, volée ou endommagée : elle n'est plus associée (la carte numérique reste publique). */
    @Transactional
    public ChipDetails deactivate(UUID chipId, String reason) {
        NfcChip chip = requireManageableChip(chipId, true);
        Instant now = now();
        chip.deactivate(now);
        chipRepository.saveAndFlush(chip);
        auditLog.record("NFC_CHIP_DEACTIVATED", "NFC_CHIP", chip.getId(), chip.getOrganizationId(),
                AuditLog.details("uid", chip.getUid(), "digitalCardId", chip.getDigitalCardId(), "reason", reason));
        eventRepository.saveAndFlush(new NfcChipEvent(chip, ChipEventType.DEACTIVATED, null, reason, currentUserId(), now));
        return details(chip);
    }

    public ChipDetails get(UUID chipId) {
        return details(requireManageableChip(chipId, false));
    }

    /**
     * @param organizationId puces de l'organisation ({@code ORGANIZATION_CARDS_MANAGE}), sinon les siennes
     * @param digitalCardId  filtre facultatif sur la carte numérique
     */
    public Page<NfcChip> list(UUID organizationId, UUID digitalCardId, Pageable pageable) {
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                Sort.by(Sort.Direction.DESC, "associatedAt"));
        if (organizationId == null) {
            return chipRepository.findPersonal(authorizationService.personalContext().userId(), digitalCardId, sorted);
        }
        authorizationService.requirePermission(organizationId, Permission.ORGANIZATION_CARDS_MANAGE);
        return chipRepository.findByOrganization(organizationId, digitalCardId, sorted);
    }

    /** Recherche par UID (SUPER_ADMIN) : toutes les associations passées et présentes de la puce. */
    public List<NfcChip> findByUid(String rawUid) {
        authorizationService.platformContext();
        String uid = rawUid == null ? "" : rawUid.replaceAll("[\\s:-]", "").toUpperCase(Locale.ROOT);
        return chipRepository.findByUidOrderByAssociatedAtDesc(uid);
    }

    private ChipTarget associationTarget(SessionCommand command) {
        if ((command.digitalCardId() == null) == (command.physicalCardId() == null) || command.chipId() != null) {
            throw new BusinessRuleException("NFC_SESSION_INVALID",
                    "Une association vise soit une carte numérique (puce autonome), soit une carte physique NFC.");
        }
        if (command.physicalCardId() == null) {
            return targets.standalone(command.digitalCardId());
        }
        ChipTarget target = targets.physicalCard(command.physicalCardId());
        requireNoActiveChip(target);
        return target;
    }

    private ChipTarget reassociationTarget(SessionCommand command) {
        if (command.digitalCardId() == null || command.physicalCardId() != null) {
            throw new BusinessRuleException("NFC_SESSION_INVALID", "Une réassociation vise une autre carte numérique.");
        }
        NfcChip chip = requireManageableChip(requireChipId(command), false);
        ChipTarget target = targets.standalone(command.digitalCardId());
        if (chip.getStatus() != ChipStatus.ACTIVE) {
            throw new BusinessRuleException("NFC_CHIP_NOT_ACTIVE", "Cette puce n'est plus active.");
        }
        if (chip.getPhysicalCardId() != null) {
            throw new BusinessRuleException("NFC_CHIP_BOUND_TO_PHYSICAL_CARD",
                    "La puce d'une carte physique reste liée à sa carte numérique (son QR Code est imprimé).");
        }
        return target;
    }

    private ChipTarget replacementTarget(UUID chipId) {
        NfcChip chip = requireManageableChip(chipId, false);
        if (chip.getStatus() == ChipStatus.REPLACED) {
            throw new BusinessRuleException("NFC_CHIP_ALREADY_REPLACED", "Cette puce a déjà été remplacée.");
        }
        return chip.target();
    }

    private NfcChip associate(ChipTarget target, String uid, ChipModel model, UUID actorId, Instant now) {
        requireFits(model, target);
        requireUidAvailable(uid);
        requireNoActiveChip(target);
        NfcChip chip = chipRepository.saveAndFlush(new NfcChip(uid, model, target, now));
        eventRepository.saveAndFlush(new NfcChipEvent(chip, ChipEventType.ASSOCIATED, null, null, actorId, now));
        return chip;
    }

    private NfcChip reassociate(UUID chipId, ChipTarget target, String uid, UUID actorId, Instant now) {
        NfcChip chip = chipRepository.findLockedById(chipId).orElseThrow(NfcChipService::chipNotFound);
        targets.requireManageable(chip.getDigitalCardId());
        if (!chip.getUid().equals(uid)) {
            throw new BusinessRuleException("NFC_UID_MISMATCH", "La puce écrite n'est pas celle de la session.");
        }
        requireFits(chip.getModel(), target);
        chip.reassociate(target, now);
        chipRepository.saveAndFlush(chip);
        eventRepository.saveAndFlush(new NfcChipEvent(chip, ChipEventType.REASSOCIATED, null, null, actorId, now));
        return chip;
    }

    /** La nouvelle puce reprend la cible de l'ancienne, qui devient remplacée. */
    private NfcChip replace(UUID chipId, String uid, ChipModel model, UUID actorId, String note, Instant now) {
        NfcChip replaced = chipRepository.findLockedById(chipId).orElseThrow(NfcChipService::chipNotFound);
        if (note == null) {
            targets.requireManageable(replaced.getDigitalCardId());
        }
        if (replaced.getUid().equals(uid)) {
            throw new BusinessRuleException("NFC_SAME_CHIP", "La puce de remplacement doit être une autre puce.");
        }
        ChipTarget target = replaced.target();
        requireFits(model, target);
        requireUidAvailable(uid);
        NfcChip replacement = new NfcChip(uid, model, target, now);
        replaced.replaceBy(replacement, now);
        chipRepository.saveAndFlush(replaced);
        chipRepository.saveAndFlush(replacement);
        eventRepository.save(new NfcChipEvent(replaced, ChipEventType.REPLACED, replacement.getId(), note, actorId, now));
        eventRepository.saveAndFlush(new NfcChipEvent(replacement, ChipEventType.ASSOCIATED, replaced.getId(), note,
                actorId, now));
        return replacement;
    }

    private NfcChip requireManageableChip(UUID chipId, boolean locked) {
        NfcChip chip = (locked ? chipRepository.findLockedById(chipId) : chipRepository.findById(chipId))
                .orElseThrow(NfcChipService::chipNotFound);
        try {
            targets.requireManageable(chip.getDigitalCardId());
        } catch (ResourceNotFoundException ex) {
            throw chipNotFound();
        }
        return chip;
    }

    private void requireNoActiveChip(ChipTarget target) {
        if (target.physicalCardId() != null
                && chipRepository.existsByPhysicalCardIdAndStatus(target.physicalCardId(), ChipStatus.ACTIVE)) {
            throw new ConflictException("NFC_PHYSICAL_CARD_HAS_CHIP",
                    "Cette carte physique a déjà une puce active : remplacez-la.");
        }
    }

    private void requireUidAvailable(String uid) {
        if (chipRepository.existsByUidAndStatus(uid, ChipStatus.ACTIVE)) {
            throw new ConflictException("NFC_CHIP_ALREADY_ASSOCIATED", "Cette puce est déjà associée à une carte.");
        }
    }

    private static void requireFits(ChipModel model, ChipTarget target) {
        if (!model.fits(NdefUriMessage.tlv(target.ndefUrl()))) {
            throw new BusinessRuleException("NFC_CAPACITY_EXCEEDED",
                    "L'URL ne tient pas dans la mémoire d'une puce " + model.name() + ".");
        }
    }

    private static UUID requireChipId(SessionCommand command) {
        if (command.chipId() == null) {
            throw new BusinessRuleException("NFC_SESSION_INVALID", "La puce concernée est requise.");
        }
        return command.chipId();
    }

    private ChipDetails details(NfcChip chip) {
        return new ChipDetails(chip, eventRepository.findByChipIdOrderBySequenceAsc(chip.getId()));
    }

    private UUID currentUserId() {
        return authorizationService.personalContext().userId();
    }

    static ResourceNotFoundException chipNotFound() {
        return new ResourceNotFoundException("NFC_CHIP_NOT_FOUND", "Puce introuvable.");
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }
}
