package com.splitter.web;

import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class OpenApiConfig {

    /**
     * Describes {@code POST /api/logout}, which is real but invisible to springdoc: Spring
     * Security's logout filter answers it before any controller is reached. Without this the
     * generated TypeScript client would have no logout to call.
     */
    @Bean
    OpenApiCustomizer logoutEndpoint() {
        return openApi -> openApi.path("/api/logout", new PathItem().post(new Operation()
                .operationId("logout")
                .summary("Sign out")
                .description("Ends the session and clears its cookie. Needs the CSRF header.")
                .responses(new ApiResponses()
                        .addApiResponse("204", new ApiResponse().description("Signed out"))
                        .addApiResponse("403", new ApiResponse().description("CSRF token missing or stale")))));
    }
}
