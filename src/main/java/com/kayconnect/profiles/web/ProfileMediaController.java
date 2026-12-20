package com.kayconnect.profiles.web;

import com.kayconnect.profiles.application.ProfileMediaService;
import com.kayconnect.profiles.domain.Visibility;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/profiles/{profileId}")
@Tag(name = "Médias de profil", description = "Photo de profil et documents professionnels")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "404", description = "Profil introuvable")
@ApiResponse(responseCode = "413", description = "Fichier trop volumineux pour la requête")
public class ProfileMediaController {

    private final ProfileMediaService mediaService;

    ProfileMediaController(ProfileMediaService mediaService) {
        this.mediaService = mediaService;
    }

    @PutMapping(value = "/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Définir la photo de profil", description = "JPEG, PNG ou WebP, 5 Mo maximum. Remplace la précédente.")
    @ApiResponse(responseCode = "200", description = "Photo enregistrée")
    @ApiResponse(responseCode = "422", description = "Type non autorisé, fichier vide ou trop volumineux")
    MediaResponse replacePhoto(@PathVariable UUID profileId, @RequestPart("file") MultipartFile file)
            throws IOException {
        return MediaResponse.from(mediaService.replacePhoto(profileId, file.getBytes()));
    }

    @DeleteMapping("/photo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Retirer la photo de profil")
    void deletePhoto(@PathVariable UUID profileId) {
        mediaService.deletePhoto(profileId);
    }

    @PostMapping(value = "/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Ajouter un document", description = "PDF uniquement, 10 Mo maximum, 10 documents par profil.")
    @ApiResponse(responseCode = "201", description = "Document ajouté")
    @ApiResponse(responseCode = "422", description = "Type non autorisé, fichier trop volumineux ou trop de documents")
    MediaResponse addDocument(
            @PathVariable UUID profileId,
            @RequestPart("file") MultipartFile file,
            @RequestParam(required = false) String title,
            @RequestParam(required = false) Visibility visibility) throws IOException {
        return MediaResponse.from(mediaService.addDocument(
                profileId, file.getBytes(), file.getOriginalFilename(), title, visibility));
    }

    @PutMapping("/documents/{documentId}")
    @Operation(summary = "Modifier le titre ou la visibilité d'un document")
    MediaResponse updateDocument(
            @PathVariable UUID profileId,
            @PathVariable UUID documentId,
            @Valid @RequestBody DocumentMetadataRequest request) {
        return MediaResponse.from(mediaService.updateDocument(profileId, documentId, request.title(), request.visibility()));
    }

    @DeleteMapping("/documents/{documentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer un document")
    void deleteDocument(@PathVariable UUID profileId, @PathVariable UUID documentId) {
        mediaService.deleteDocument(profileId, documentId);
    }
}
