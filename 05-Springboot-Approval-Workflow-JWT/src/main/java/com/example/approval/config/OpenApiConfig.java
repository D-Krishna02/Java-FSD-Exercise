package com.example.approval.config;

import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * The JWT travels in the HttpOnly cookie (the browser sends it automatically).
 * This scheme only documents the CSRF header. Swagger UI also fills it automatically
 * because springdoc.swagger-ui.csrf.enabled=true.
 */
@Configuration
@SecurityScheme(
        name = "csrfToken",
        type = SecuritySchemeType.APIKEY,
        in = SecuritySchemeIn.HEADER,
        paramName = "X-XSRF-TOKEN")
public class OpenApiConfig {
}
