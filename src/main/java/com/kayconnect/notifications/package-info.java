/**
 * Module Notifications : point unique d'envoi des notifications de la plateforme (compte, invitations,
 * organisations, contacts, abonnements, commandes, administration).
 *
 * <p>Boîte d'envoi transactionnelle : un module enregistre sa notification dans sa propre transaction
 * ({@link com.kayconnect.notifications.NotificationService#enqueue}) ; elle est délivrée après validation,
 * puis retentée avec un délai croissant en cas d'échec. Chaque tentative est journalisée. Les canaux sont
 * des adaptateurs ({@code NotificationChannel}) : l'email est fourni, WhatsApp et SMS s'y ajouteront sans
 * changer les modules appelants. Le contenu d'une notification sensible (lien à usage unique) est effacé
 * dès qu'elle est délivrée ou abandonnée.
 */
package com.kayconnect.notifications;
