package com.site.corebanking.core.config;

import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

@Configuration
public class OpenApiConfig {

    private static final String BEARER_AUTH = "bearerAuth";
    private static final String[] USER_ONLY_PATHS = {
            "/auth/register", "/auth/login", "/auth/refresh", "/auth/logout",
            "/accounts/*/lock", "/accounts/*/unlock" };
    private static final String[] SHARED_PATHS = { "/auth/me", "/provinces" };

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
                .pathsToMatch(StringUtils.concatenateStringArrays(USER_ONLY_PATHS, SHARED_PATHS))
                .build();
    }

    /** Mọi API không dành riêng cho USER, giống quy tắc mặc định trong SecurityConfig. */
    @Bean
    public GroupedOpenApi adminApi() {
        return GroupedOpenApi.builder()
                .group("admin")
                .displayName("Admin - Quản trị")
                .pathsToExclude(USER_ONLY_PATHS)
                .build();
    }
}
