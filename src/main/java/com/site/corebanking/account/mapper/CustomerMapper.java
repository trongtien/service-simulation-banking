package com.site.corebanking.account.mapper;

import org.springframework.stereotype.Component;

import com.site.corebanking.account.dto.requests.CreateCustomerRequest;
import com.site.corebanking.account.dto.requests.UpdateCustomerRequest;
import com.site.corebanking.account.dto.responses.CustomerResponse;
import com.site.corebanking.core.entities.CustomerEntity;
import com.site.corebanking.core.entities.CustomerTypeEntity;
import com.site.corebanking.core.entities.ProvinceEntity;

@Component
public class CustomerMapper {
    public CustomerEntity toEntity(CreateCustomerRequest request, ProvinceEntity province, String cusNo,
            CustomerTypeEntity customerType) {
        CustomerEntity customerEntity = new CustomerEntity();
        customerEntity.setCusNo(cusNo);
        customerEntity.setCccd(request.cccd());
        customerEntity.setFullName(request.fullName().trim());
        customerEntity.setPhone(request.phone());
        customerEntity.setEmail(request.email().trim());
        customerEntity.setAddress(trimToNull(request.address()));
        customerEntity.setProvince(province);
        customerEntity.setCustomerType(customerType);
        return customerEntity;
    }

    public void updateEntity(CustomerEntity customer, UpdateCustomerRequest request, ProvinceEntity province,
            CustomerTypeEntity customerType) {
        customer.setFullName(request.fullName().trim());
        customer.setPhone(request.phone());
        customer.setEmail(request.email().trim());
        customer.setAddress(trimToNull(request.address()));
        customer.setProvince(province);
        customer.setCustomerType(customerType);
    }

    public CustomerResponse toResponse(CustomerEntity customer) {
        return CustomerResponse.builder()
                .id(customer.getId())
                .cusNo(customer.getCusNo())
                .cccd(customer.getCccd())
                .fullName(customer.getFullName())
                .phone(customer.getPhone())
                .email(customer.getEmail())
                .customerTypeCode(customer.getCustomerType().getCode())
                .customerType(customer.getCustomerType().getName())
                .address(customer.getAddress())
                .provinceCode(customer.getProvince().getCode())
                .provinceName(customer.getProvince().getName())
                .createdAt(customer.getCreatedAt())
                .updatedAt(customer.getUpdatedAt())
                .build();
    }

    private static String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
