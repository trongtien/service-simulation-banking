package com.site.corebanking.auth.controllers;

import java.security.Principal;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.site.corebanking.auth.constants.MessageErrorAuth;
import com.site.corebanking.auth.services.AdminLockService;
import com.site.corebanking.core.annotation.RequireRole;
import com.site.corebanking.core.enums.RoleEnum;
import com.site.corebanking.core.exception.ErrorResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/admins")
@RequireRole(RoleEnum.ADMIN)
@RequiredArgsConstructor
@Tag(name = "Admin lock", description = "Lock and unlock admin logins")
public class AdminLockController {

    private final AdminLockService adminLockService;

    @Operation(summary = "Lock an admin", description = "Ends every session of that admin immediately. Locking a locked admin is a no-op.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Locked"),
            @ApiResponse(responseCode = "404", description = MessageErrorAuth.ADMIN_NOT_FOUND, content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "422", description = MessageErrorAuth.CANNOT_LOCK_SELF, content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping("/{username}/lock")
    public ResponseEntity<Void> lock(
            @Parameter(description = "Admin username", example = "admin.vanhanh") @PathVariable String username,
            Principal principal) {
        adminLockService.lock(username, principal.getName());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Unlock an admin", description = "The admin has to log in again; old sessions stay ended.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Unlocked"),
            @ApiResponse(responseCode = "404", description = MessageErrorAuth.ADMIN_NOT_FOUND, content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping("/{username}/unlock")
    public ResponseEntity<Void> unlock(
            @Parameter(description = "Admin username", example = "admin.vanhanh") @PathVariable String username,
            Principal principal) {
        adminLockService.unlock(username, principal.getName());
        return ResponseEntity.noContent().build();
    }
}
