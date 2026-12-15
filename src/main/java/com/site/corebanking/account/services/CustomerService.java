package com.site.corebanking.account.services;

import com.site.corebanking.account.dto.query.CustomerSearchQuery;
import com.site.corebanking.account.dto.requests.CreateCustomerRequest;
import com.site.corebanking.account.dto.requests.UpdateCustomerRequest;
import com.site.corebanking.account.dto.responses.CustomerResponse;
import com.site.corebanking.core.entities.CustomerEntity;
import com.site.corebanking.core.utils.CommonPaginationQuery;
import com.site.corebanking.core.utils.PageResponse;

public interface CustomerService {
    CustomerEntity create(CreateCustomerRequest customerRequest);

    CustomerEntity getById(Long customerId);

    CustomerEntity update(Long customerId, UpdateCustomerRequest customerRequest);

    /**
     * Xóa mềm (is_deleted = true); chỉ được khi mọi tài khoản của khách hàng đã
     * CLOSED.
     */
    void delete(Long customerId);

    PageResponse<CustomerResponse> getAll(CustomerSearchQuery query, CommonPaginationQuery pagination);
}
