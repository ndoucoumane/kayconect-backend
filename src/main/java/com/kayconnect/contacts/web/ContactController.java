package com.kayconnect.contacts.web;

import com.kayconnect.common.web.PageResponse;
import com.kayconnect.contacts.application.ContactActivityService;
import com.kayconnect.contacts.application.ContactExportService;
import com.kayconnect.contacts.application.ContactService;
import com.kayconnect.contacts.domain.ContactCategory;
import com.kayconnect.contacts.domain.LeadStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/contacts")
@Tag(name = "Contacts", description = "Contacts et prospects : personnels, ou d'entreprise (paramètre organizationId)")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "403", description = "Compte non actif ou permission insuffisante")
public class ContactController {

    private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);
    private static final MediaType VCARD = new MediaType("text", "vcard", StandardCharsets.UTF_8);

    private final ContactService contactService;
    private final ContactActivityService activityService;
    private final ContactExportService exportService;

    ContactController(ContactService contactService, ContactActivityService activityService,
            ContactExportService exportService) {
        this.contactService = contactService;
        this.activityService = activityService;
        this.exportService = exportService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Enregistrer un contact", description = "Personnel, ou d'entreprise (permission CONTACTS_COLLECT).")
    @ApiResponse(responseCode = "422", description = "Nom/entreprise ou email/téléphone manquant, tags invalides")
    ContactResponse create(@Valid @RequestBody ContactRequest request) {
        return ContactResponse.from(contactService.create(request.organizationId(), request.toDetails(), request.tags(),
                request.toConsent()));
    }

    @GetMapping
    @Operation(summary = "Rechercher des contacts",
            description = "Sans organizationId : contacts personnels. Avec : contacts d'entreprise visibles "
                    + "(tous avec CONTACTS_MANAGE, sinon ceux que vous avez collectés). Les plus récents d'abord.")
    PageResponse<ContactResponse> list(
            @Parameter(description = "Organisation (contacts d'entreprise)") @RequestParam(required = false) UUID organizationId,
            @Parameter(description = "Texte recherché (nom, prénom, entreprise, email)") @RequestParam(required = false) String q,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) ContactCategory category,
            @RequestParam(required = false) LeadStatus status,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return PageResponse.from(contactService.list(organizationId, q, tag, category, status, pageable),
                ContactResponse::from);
    }

    @GetMapping("/tags")
    @Operation(summary = "Tags utilisés dans le périmètre")
    List<String> tags(@RequestParam(required = false) UUID organizationId) {
        return contactService.tags(organizationId);
    }

    @GetMapping(value = "/export.csv", produces = "text/csv")
    @Operation(summary = "Exporter en CSV", description = "UTF-8, séparateur « ; », formules neutralisées.")
    ResponseEntity<byte[]> exportCsv(@RequestParam(required = false) UUID organizationId) {
        return download(exportService.csv(organizationId), CSV, "contacts-kayconnect.csv");
    }

    @GetMapping(value = "/export.vcf", produces = "text/vcard")
    @Operation(summary = "Exporter en vCard", description = "Pour import dans un carnet d'adresses.")
    ResponseEntity<byte[]> exportVCards(@RequestParam(required = false) UUID organizationId) {
        return download(exportService.vCards(organizationId), VCARD, "contacts-kayconnect.vcf");
    }

    @GetMapping("/reminders/due")
    @Operation(summary = "Mes rappels à traiter", description = "Rappels non faits échus avant la date (maintenant par défaut).")
    List<ContactDetailResponse.Reminder> dueReminders(@RequestParam(required = false) Instant before) {
        return activityService.dueReminders(before == null ? Instant.now() : before).stream()
                .map(ContactDetailResponse.Reminder::from).toList();
    }

    @PatchMapping("/reminders/{reminderId}")
    @Operation(summary = "Marquer un rappel comme fait (ou le rouvrir)")
    ContactDetailResponse.Reminder updateReminder(@PathVariable UUID reminderId,
            @RequestBody ReminderStatusRequest request) {
        return ContactDetailResponse.Reminder.from(activityService.completeReminder(reminderId, request.done()));
    }

    @GetMapping("/{contactId}")
    @Operation(summary = "Consulter un contact", description = "Avec notes, interactions et mes rappels.")
    @ApiResponse(responseCode = "404", description = "Contact introuvable ou inaccessible")
    ContactDetailResponse get(@PathVariable UUID contactId) {
        return ContactDetailResponse.from(contactService.get(contactId));
    }

    @PutMapping("/{contactId}")
    @Operation(summary = "Modifier un contact", description = "Remplacement complet ; organizationId est ignoré.")
    ContactResponse update(@PathVariable UUID contactId, @Valid @RequestBody ContactRequest request) {
        return ContactResponse.from(contactService.update(contactId, request.toDetails(), request.tags(),
                request.toConsent()));
    }

    @DeleteMapping("/{contactId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Effacer définitivement un contact",
            description = "Droit à l'effacement : contact, notes, interactions et rappels supprimés ; seule une trace sans "
                    + "donnée personnelle est conservée.")
    void erase(@PathVariable UUID contactId) {
        contactService.erase(contactId);
    }

    @PostMapping("/{contactId}/notes")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Ajouter une note")
    ContactDetailResponse.Note addNote(@PathVariable UUID contactId, @Valid @RequestBody NoteRequest request) {
        return ContactDetailResponse.Note.from(activityService.addNote(contactId, request.body()));
    }

    @DeleteMapping("/{contactId}/notes/{noteId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer une de mes notes")
    void deleteNote(@PathVariable UUID contactId, @PathVariable UUID noteId) {
        activityService.deleteNote(contactId, noteId);
    }

    @PostMapping("/{contactId}/interactions")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Ajouter une interaction à l'historique")
    ContactDetailResponse.Interaction addInteraction(@PathVariable UUID contactId,
            @Valid @RequestBody InteractionRequest request) {
        return ContactDetailResponse.Interaction.from(
                activityService.addInteraction(contactId, request.type(), request.occurredAt(), request.summary()));
    }

    @PostMapping("/{contactId}/reminders")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Programmer un rappel", description = "Personnel ; la notification arrivera avec le lot 14.")
    ContactDetailResponse.Reminder addReminder(@PathVariable UUID contactId, @Valid @RequestBody ReminderRequest request) {
        return ContactDetailResponse.Reminder.from(activityService.addReminder(contactId, request.title(), request.dueAt()));
    }

    private static ResponseEntity<byte[]> download(byte[] content, MediaType type, String filename) {
        return ResponseEntity.ok()
                .contentType(type)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                .cacheControl(CacheControl.noStore())
                .body(content);
    }
}
