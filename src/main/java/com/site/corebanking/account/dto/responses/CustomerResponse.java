package com.site.corebanking.account.dto.responses;

import java.time.LocalDateTime;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class CustomerResponse {
    private Long id;
    private String cusNo;
    private String cccd;
    private String fullName;
    private String email;
    private String phone;
    private String address;
    private String provinceCode;
    private String provinceName;
    private String customerTypeCode;
    private String customerType;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
