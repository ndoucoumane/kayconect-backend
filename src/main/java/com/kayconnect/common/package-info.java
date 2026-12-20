/**
 * Module Common : noyau partagé (classe de base des entités auditées, exceptions métier,
 * gestion centralisée des erreurs RFC 9457, pagination, principal authentifié, validations).
 *
 * <p>Module ouvert : ses sous-packages sont utilisables par tous les autres modules. Il ne dépend
 * d'aucun module métier.
 */
@ApplicationModule(displayName = "Common", type = ApplicationModule.Type.OPEN)
package com.kayconnect.common;

import org.springframework.modulith.ApplicationModule;
