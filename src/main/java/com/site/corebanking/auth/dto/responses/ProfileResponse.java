package com.site.corebanking.auth.dto.responses;

import com.fasterxml.jackson.annotation.JsonInclude;

import com.site.corebanking.core.entities.UserEntity;
import com.site.corebanking.core.enums.RoleEnum;

import io.swagger.v3.oas.annotations.media.Schema;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ProfileResponse(
        String username,

        RoleEnum role,

        @Schema(description = "Chỉ có với USER", example = "792001414458")
        String cusNo,

        @Schema(description = "Chỉ có với USER", example = "Nguyen Van A")
        String fullName) {

    public static ProfileResponse from(UserEntity user) {
        return new ProfileResponse(user.getUsername(), RoleEnum.USER, user.getCustomer().getCusNo(),
                user.getCustomer().getFullName());
    }

    public static ProfileResponse ofAdmin(String username) {
        return new ProfileResponse(username, RoleEnum.ADMIN, null, null);
    }
}
