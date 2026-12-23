package com.spring.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

@Configuration
public class OpenApiConfig {

	@Bean
	public OpenAPI employeeOpenAPI() {
		final String schemeName = "bearerAuth";
		return new OpenAPI()
				.info(new Info()
						.title("Employee Management REST API")
						.version("2.0.0")
						.description("Production-ready Spring Boot REST API with DTOs, Pagination, JWT Security, Versioning (v1 & v2), Flyway, Caffeine Caching, ETag, CORS, Idempotency, Optimistic Locking, Rate Limiting, and Observability."))
				.addSecurityItem(new SecurityRequirement().addList(schemeName))
				.components(new Components()
						.addSecuritySchemes(schemeName, new SecurityScheme()
								.name(schemeName)
								.type(SecurityScheme.Type.HTTP)
								.scheme("bearer")
								.bearerFormat("JWT")));
	}
}
