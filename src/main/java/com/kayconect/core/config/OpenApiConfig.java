package com.kayconect.core.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Métadonnées de la documentation OpenAPI exposée via Swagger UI.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI kayconectOpenApi(@Value("${kayconect.api.version:v1}") String apiVersion) {
        return new OpenAPI()
                .info(new Info()
                        .title("KayConect API")
                        .version(apiVersion)
                        .description("Le contact devient connexion. API REST de la plateforme SaaS KayConect.")
                        .license(new License().name("Propriétaire")));
    }
}
