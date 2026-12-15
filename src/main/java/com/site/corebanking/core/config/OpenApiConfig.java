package com.site.corebanking.core.config;

import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.site.corebanking.core.enums.RoleEnum;
import com.site.corebanking.core.services.SecurityEndpointAccessManagerService;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

@Configuration
public class OpenApiConfig {

    private static final String BEARER_AUTH = "bearerAuth";
    // API public không gắn role, nên phải chia nhóm theo URL
    private static final String[] USER_PUBLIC_PATHS = { "/auth/register", "/auth/login", "/auth/refresh" };
    private static final String ADMIN_AUTH_PATHS = "/auth/admin/**";

    @Bean
    public OpenAPI coreBankingOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Mini Core Banking API")
                        .description("API quản lý khách hàng, tài khoản và giao dịch")
                        .version("v1"))
                .components(new Components().addSecuritySchemes(BEARER_AUTH, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH));
    }

    @Bean
    public GroupedOpenApi userApi() {
        return GroupedOpenApi.builder()
                .group("user")
                .displayName("User - Khách hàng")
                .pathsToExclude(ADMIN_AUTH_PATHS)
                .addOpenApiMethodFilter(method -> SecurityEndpointAccessManagerService.canAccess(method, RoleEnum.USER))
                .build();
    }

    @Bean
    public GroupedOpenApi adminApi() {
        return GroupedOpenApi.builder()
                .group("admin")
                .displayName("Admin - Quản trị")
                .pathsToExclude(USER_PUBLIC_PATHS)
                .addOpenApiMethodFilter(method -> SecurityEndpointAccessManagerService.canAccess(method, RoleEnum.ADMIN))
                .build();
    }
}
