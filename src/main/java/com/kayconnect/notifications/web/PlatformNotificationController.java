package com.kayconnect.notifications.web;

import com.kayconnect.common.web.PageResponse;
import com.kayconnect.notifications.NotificationCategory;
import com.kayconnect.notifications.application.NotificationAdminService;
import com.kayconnect.notifications.domain.NotificationStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/platform/notifications")
@Tag(name = "Administration — notifications", description = "Journal des notifications et des tentatives (SUPER_ADMIN)")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "403", description = "Réservé à l'administration KayConnect")
public class PlatformNotificationController {

    private final NotificationAdminService adminService;

    PlatformNotificationController(NotificationAdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping
    @Operation(summary = "Rechercher des notifications", description = "Plus récentes d'abord, sans leur contenu.")
    PageResponse<NotificationResponse> search(@RequestParam(required = false) NotificationStatus status,
            @RequestParam(required = false) NotificationCategory category,
            @Parameter(description = "Adresse exacte du destinataire") @RequestParam(required = false) String recipient,
            @ParameterObject @PageableDefault(size = 50) Pageable pageable) {
        return PageResponse.from(adminService.search(status, category, recipient, pageable), NotificationResponse::summary);
    }

    @GetMapping("/{notificationId}")
    @Operation(summary = "Détail d'une notification", description = "Contenu (s'il n'est pas effacé) et tentatives.")
    @ApiResponse(responseCode = "404", description = "Notification introuvable")
    NotificationResponse get(@PathVariable UUID notificationId) {
        return NotificationResponse.detail(adminService.get(notificationId));
    }

    @PostMapping("/{notificationId}/retry")
    @Operation(summary = "Relancer une notification abandonnée", description = "Nouveau cycle de tentatives.")
    @ApiResponse(responseCode = "404", description = "Notification introuvable")
    @ApiResponse(responseCode = "422", description = "Notification non abandonnée, ou contenu effacé")
    NotificationResponse retry(@PathVariable UUID notificationId) {
        return NotificationResponse.detail(adminService.retry(notificationId));
    }
}
