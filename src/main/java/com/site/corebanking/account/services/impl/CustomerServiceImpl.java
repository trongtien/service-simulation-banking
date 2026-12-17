package com.site.corebanking.account.services.impl;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.site.corebanking.account.constants.MessageErrorCustomer;
import com.site.corebanking.account.dto.query.CustomerSearchQuery;
import com.site.corebanking.account.dto.requests.CreateCustomerRequest;
import com.site.corebanking.account.dto.requests.UpdateCustomerRequest;
import com.site.corebanking.account.dto.responses.CustomerResponse;
import com.site.corebanking.account.mapper.CustomerMapper;
import com.site.corebanking.account.services.CustomerService;
import com.site.corebanking.auth.constants.CacheKeyCustomer;
import com.site.corebanking.core.entities.CustomerEntity;
import com.site.corebanking.core.entities.CustomerTypeEntity;
import com.site.corebanking.core.entities.ProvinceEntity;
import com.site.corebanking.core.enums.AccountStatusEnum;
import com.site.corebanking.core.exception.BusinessException;
import com.site.corebanking.core.exception.ResourceNotFoundException;
import com.site.corebanking.core.exception.UnprocessableEntityException;
import com.site.corebanking.core.repositories.AccountRepository;
import com.site.corebanking.core.repositories.CustomerRepository;
import com.site.corebanking.core.repositories.CustomerTypeRepository;
import com.site.corebanking.core.repositories.ProvinceRepository;
import com.site.corebanking.core.security.SessionRevokeService;
import com.site.corebanking.core.services.CusNoGenerator;
import com.site.corebanking.core.services.SpecificationBuilder;
import com.site.corebanking.core.utils.CommonPaginationQuery;
import com.site.corebanking.core.utils.PageResponse;
import com.site.corebanking.core.utils.RangeValidator;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CustomerServiceImpl implements CustomerService {

    private final CustomerRepository customerRepository;
    private final CustomerMapper customerMapper;
    private final ProvinceRepository provinceRepository;
    private final CustomerTypeRepository customerTypeRepository;
    private final AccountRepository accountRepository;
    private final SessionRevokeService sessionRevokeService;
    private final CusNoGenerator cusNoGenerator;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public CustomerEntity create(CreateCustomerRequest customerRequest) {
        if (customerRepository.existsByEmail(customerRequest.email())) {
            throw new BusinessException(MessageErrorCustomer.INVLAID_EIXST_EMAIL);
        }

        if (customerRepository.existsByPhone(customerRequest.phone())) {
            throw new BusinessException(MessageErrorCustomer.INVLAID_EIXST_PHONE);
        }

        if (customerRepository.existsByCccd(customerRequest.cccd())) {
            throw new BusinessException(MessageErrorCustomer.INVALID_EXIST_CCCD);
        }

        ProvinceEntity province = findProvince(customerRequest.provinceCode());
        CustomerTypeEntity customerType = findCustomerType(customerRequest.customerTypeCode());
        String cusNo = cusNoGenerator.generate(customerRequest.cccd(), customerRequest.phone(), province.getCode());
        CustomerEntity newCustomer = customerMapper.toEntity(customerRequest, province, cusNo, customerType);

        try {
            return customerRepository.save(newCustomer);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(MessageErrorCustomer.DUPLICATE_CUSTOMER);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerEntity getById(Long customerId) {
        return customerRepository.findByIdAndDeletedFalse(customerId)
                .orElseThrow(() -> new ResourceNotFoundException(MessageErrorCustomer.NOT_FOUND_ID));
    }

    @Override
    @Transactional
    public CustomerEntity update(Long customerId, UpdateCustomerRequest customerRequest) {
        CustomerEntity customer = lockActiveCustomer(customerId);

        if (customerRepository.existsByEmailAndIdNot(customerRequest.email(), customerId)) {
            throw new BusinessException(MessageErrorCustomer.INVLAID_EIXST_EMAIL);
        }

        if (customerRepository.existsByPhoneAndIdNot(customerRequest.phone(), customerId)) {
            throw new BusinessException(MessageErrorCustomer.INVLAID_EIXST_PHONE);
        }

        ProvinceEntity province = findProvince(customerRequest.provinceCode());
        CustomerTypeEntity customerType = findCustomerType(customerRequest.customerTypeCode());
        customerMapper.updateEntity(customer, customerRequest, province, customerType);

        try {
            CustomerEntity saved = customerRepository.saveAndFlush(customer);
            eventPublisher.publishEvent(new CacheKeyCustomer.ProfileChangeEvent(customer.getCusNo()));
            return saved;
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(MessageErrorCustomer.INVLAID_EMAIL_OR_PHONE);
        }
    }

    @Override
    @Transactional
    public void delete(Long customerId) {
        CustomerEntity customer = lockActiveCustomer(customerId);

        if (accountRepository.existsByCustomerCusNoAndAccountStatusNot(customer.getCusNo(),
                AccountStatusEnum.CLOSED)) {
            throw new UnprocessableEntityException(MessageErrorCustomer.HAS_OPEN_ACCOUNTS);
        }

        eventPublisher.publishEvent(new CacheKeyCustomer.ProfileChangeEvent(customer.getCusNo()));
        customer.setDeleted(true);

        sessionRevokeService.revokeCustomerSessions(customer.getCusNo());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CustomerResponse> getAll(CustomerSearchQuery query, CommonPaginationQuery pagination) {
        RangeValidator.requireOrdered(query.createdFrom(), query.createdTo(),
                MessageErrorCustomer.INVALID_CREATED_RANGE);

        Specification<CustomerEntity> filter = SpecificationBuilder.<CustomerEntity>builder()
                .equal("deleted", false)
                .likeAny(query.keyword(), "fullName", "email", "phone")
                .equal("cusNo", query.cusNo())
                .equal("cccd", query.cccd())
                .equal("province.code", query.provinceCode())
                .equal("province.region", query.region())
                .betweenDates("createdAt", query.createdFrom(), query.createdTo())
                .build();

        return PageResponse.from(customerRepository
                .findAll(filter, pagination.toPageable())
                .map(customerMapper::toResponse));
    }

    private CustomerEntity lockActiveCustomer(Long customerId) {
        return customerRepository.findActiveByIdForUpdate(customerId)
                .orElseThrow(() -> new ResourceNotFoundException(MessageErrorCustomer.NOT_FOUND_ID));
    }

    private ProvinceEntity findProvince(String provinceCode) {
        return provinceRepository.findById(provinceCode)
                .orElseThrow(() -> new BusinessException(MessageErrorCustomer.INVALID_PROVINCE));
    }

    private CustomerTypeEntity findCustomerType(String customerTypeCode) {
        return customerTypeRepository.findById(customerTypeCode)
                .orElseThrow(() -> new BusinessException(MessageErrorCustomer.INVALID_CUSTOMER_TYPE));
    }
}
