package com.leeanh.badminton.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    private static final String SECURITY_SCHEME_NAME = "BearerAuth";

    @Bean
    public OpenAPI badmintonOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Badminton Court Booking & Management API")
                        .version("1.0.0")
                        .description("RESTful API for Badminton Court discovery, real-time slot availability, "
                                + "concurrency-safe court reservations, payment tracking, and management analytics.")
                        .contact(new Contact()
                                .name("LeeAnhs06")
                                .url("https://github.com/LeeAnhs06/badminton-booking-api"))
                        .license(new License()
                                .name("MIT License")
                                .url("https://opensource.org/licenses/MIT")))
                .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME_NAME))
                .components(new Components()
                        .addSecuritySchemes(SECURITY_SCHEME_NAME, new SecurityScheme()
                                .name(SECURITY_SCHEME_NAME)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Provide the JWT Access Token obtained from /api/v1/auth/login")));
    }
}
