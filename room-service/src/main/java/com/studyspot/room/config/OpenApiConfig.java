package com.studyspot.room.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** OpenAPI docs, shown in the gateway's Swagger UI. Server "/" = same origin as the gateway. */
@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI roomServiceOpenApi() {
        return new OpenAPI()
                .info(new Info().title("room-service").version("v1")
                        .description("Rooms and equipment of the StudySpot library"))
                .servers(List.of(new Server().url("/")))
                .components(new Components().addSecuritySchemes("bearer",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearer"));
    }
}
