package com.site.corebanking.auth.controllers;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.site.corebanking.auth.constants.MessageErrorAuth;
import com.site.corebanking.auth.dto.requests.AdminLoginRequest;
import com.site.corebanking.auth.dto.requests.RefreshTokenRequest;
import com.site.corebanking.auth.dto.responses.TokenResponse;
import com.site.corebanking.auth.services.AdminAuthService;
import com.site.corebanking.core.annotation.PublicEndpoint;
import com.site.corebanking.core.annotation.RequireRole;
import com.site.corebanking.core.constants.MessageResponseCommon;
import com.site.corebanking.core.enums.RoleEnum;
import com.site.corebanking.core.exception.ErrorResponse;
import com.site.corebanking.core.security.AccessTokenIssuer;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/auth/admin")
@RequiredArgsConstructor
@Tag(name = "Admin auth", description = "Admin login and tokens")
public class AdminAuthController {

    private final AdminAuthService adminAuthService;

    @Operation(summary = "Admin login", description = "Opens a session on one device and returns an access token and a refresh token.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = MessageResponseCommon.RESPONSE_SUCCESS, content = @Content(schema = @Schema(implementation = TokenResponse.class))),
            @ApiResponse(responseCode = "401", description = MessageErrorAuth.INVALID_CREDENTIALS, content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @SecurityRequirements
    @PublicEndpoint
    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody AdminLoginRequest request) {
        return ResponseEntity.ok(adminAuthService.login(request));
    }

    @Operation(summary = "Refresh admin tokens", description = "Exchanges a refresh token for a new pair. The old refresh token stops working; "
            + "the session still ends at its original deadline.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = MessageResponseCommon.RESPONSE_SUCCESS, content = @Content(schema = @Schema(implementation = TokenResponse.class))),
            @ApiResponse(responseCode = "401", description = MessageErrorAuth.INVALID_REFRESH_TOKEN, content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @SecurityRequirements
    @PublicEndpoint
    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(adminAuthService.refresh(request.refreshToken()));
    }

    @Operation(summary = "Admin logout", description = "Ends the current session: its access token and refresh token stop working immediately.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Logged out"),
            @ApiResponse(responseCode = "401", description = MessageResponseCommon.RESPONSE_UNAUTHORIZED, content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @RequireRole(RoleEnum.ADMIN)
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        adminAuthService.logout(Long.valueOf(jwt.getClaimAsString(AccessTokenIssuer.CLAIM_SESSION_ID)));
        return ResponseEntity.noContent().build();
    }
}
