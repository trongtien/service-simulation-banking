package com.site.corebanking.auth.controllers;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.site.corebanking.auth.dto.responses.ProfileResponse;
import com.site.corebanking.auth.services.AuthService;
import com.site.corebanking.core.annotation.PrivateEndpoint;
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
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/** Dùng chung cho USER và ADMIN. */
@RestController
@RequestMapping("/auth")
@PrivateEndpoint
@RequiredArgsConstructor
@Tag(name = "Profile", description = "The logged-in user or admin")
public class ProfileController {

    private final AuthService authService;

    @Operation(summary = "Get the logged-in user")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = MessageResponseCommon.RESPONSE_SUCCESS, content = @Content(schema = @Schema(implementation = ProfileResponse.class))),
            @ApiResponse(responseCode = "401", description = MessageResponseCommon.RESPONSE_UNAUTHORIZED, content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/me")
    public ResponseEntity<ProfileResponse> me(@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        RoleEnum role = RoleEnum.valueOf(jwt.getClaimAsString(AccessTokenIssuer.CLAIM_ROLE));
        return ResponseEntity.ok(authService.getProfile(jwt.getSubject(), role));
    }
}
