package com.fintech.credito.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Motor de Credito - Avaliacao Integrada")
                        .version("0.4.1")
                        .description("Cadastro e login JWT; área do titular e operações didáticas de crédito. "
                                + "Rotas de cliente e analista exigem Bearer token; registro/login são públicos."))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP)
                                .scheme("bearer").bearerFormat("JWT")
                                .description("JWT Bearer emitido por POST /auth/login")));
    }
}
