package com.training.employee_management.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(info = @Info(
        title = "Employee Management API",
        version = "1.0",
        description = "Spring Boot Employee Management REST API with MongoDB"
))
public class OpenApiConfig {
}