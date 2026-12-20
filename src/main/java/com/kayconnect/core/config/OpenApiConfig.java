package com.kayconnect.core.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Métadonnées de la documentation OpenAPI exposée via Swagger UI. Toutes les opérations exigent
 * un JWT Bearer, sauf celles qui déclarent explicitement l'inverse (authentification).
 */
@Configuration
public class OpenApiConfig {

    static final String BEARER_SCHEME = "bearerAuth";

    @Bean
    OpenAPI kayconnectOpenApi(@Value("${kayconnect.api.version:v1}") String apiVersion) {
        return new OpenAPI()
                .info(new Info()
                        .title("KayConnect API")
                        .version(apiVersion)
                        .description("Le contact devient connexion. API REST de la plateforme SaaS KayConnect.")
                        .license(new License().name("Propriétaire")))
                .components(new Components().addSecuritySchemes(BEARER_SCHEME, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("Access token obtenu via POST /api/v1/auth/login")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME));
    }
}
