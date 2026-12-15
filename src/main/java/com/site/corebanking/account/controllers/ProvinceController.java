package com.site.corebanking.account.controllers;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.site.corebanking.account.dto.responses.ProvinceResponse;
import com.site.corebanking.account.services.ProvinceService;
import com.site.corebanking.core.annotation.PrivateEndpoint;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/provinces")
@PrivateEndpoint
@RequiredArgsConstructor
@Tag(name = "Province", description = "Province / city reference data")
public class ProvinceController {

    private final ProvinceService provinceService;

    @Operation(summary = "List provinces", description = "34 provinces/cities; use 'code' as provinceCode when creating/updating a customer.")
    @GetMapping
    public ResponseEntity<List<ProvinceResponse>> getAll() {
        List<ProvinceResponse> provinces = provinceService.getAll().stream()
                .map(ProvinceResponse::from)
                .toList();

        return ResponseEntity.ok(provinces);
    }
}
