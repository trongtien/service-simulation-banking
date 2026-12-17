package com.site.corebanking.account.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import com.site.corebanking.account.constants.MessageErrorCustomer;
import com.site.corebanking.account.dto.requests.CreateCustomerRequest;
import com.site.corebanking.account.dto.requests.UpdateCustomerRequest;
import com.site.corebanking.account.mapper.CustomerMapper;
import com.site.corebanking.account.services.impl.CustomerServiceImpl;
import com.site.corebanking.auth.constants.CacheKeyCustomer;
import com.site.corebanking.core.entities.CustomerEntity;
import com.site.corebanking.core.entities.CustomerTypeEntity;
import com.site.corebanking.core.entities.ProvinceEntity;
import com.site.corebanking.core.enums.AccountStatusEnum;
import com.site.corebanking.core.enums.RegionEnum;
import com.site.corebanking.core.exception.BusinessException;
import com.site.corebanking.core.exception.ResourceNotFoundException;
import com.site.corebanking.core.exception.UnprocessableEntityException;
import com.site.corebanking.core.repositories.AccountRepository;
import com.site.corebanking.core.repositories.CustomerRepository;
import com.site.corebanking.core.repositories.CustomerTypeRepository;
import com.site.corebanking.core.repositories.ProvinceRepository;
import com.site.corebanking.core.security.SessionRevokeService;
import com.site.corebanking.core.services.CusNoGenerator;

@ExtendWith(MockitoExtension.class)
public class CustomerServiceTest {
    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private CustomerMapper customerMapper;

    @Mock
    private ProvinceRepository provinceRepository;

    @Mock
    private CustomerTypeRepository customerTypeRepository;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private SessionRevokeService sessionRevokeService;

    @Mock
    private CusNoGenerator cusNoGenerator;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private CustomerServiceImpl customerService;

    private CreateCustomerRequest validRequest;
    private UpdateCustomerRequest updateRequest;
    private ProvinceEntity hoChiMinh;
    private ProvinceEntity haNoi;
    private CustomerTypeEntity individual;
    private CustomerTypeEntity vip;

    @BeforeEach
    void setUp() {
        validRequest = new CreateCustomerRequest(
                "Nguyen Van A", "079203001234", "0912345678", "a@example.com", "INDIVIDUAL", "123 Nguyen Hue, Quan 1",
                "79");
        updateRequest = new UpdateCustomerRequest(
                "Nguyen Van B", "0987654321", "b@example.com", "VIP", "1 Trang Tien, Hoan Kiem", "01");
        hoChiMinh = new ProvinceEntity("79", "TP. Hồ Chí Minh", RegionEnum.SOUTH);
        haNoi = new ProvinceEntity("01", "Hà Nội", RegionEnum.NORTH);
        individual = new CustomerTypeEntity("INDIVIDUAL", "Khách hàng Cá nhân", new BigDecimal("500000000"));
        vip = new CustomerTypeEntity("VIP", "Khách hàng VIP", new BigDecimal("2000000000"));
    }

    @Test
    void create_success() {
        CustomerEntity entity = new CustomerEntity();
        when(provinceRepository.findById("79")).thenReturn(Optional.of(hoChiMinh));
        when(cusNoGenerator.generate("079203001234", "0912345678", "79")).thenReturn("791234567890");
        when(customerTypeRepository.findById("INDIVIDUAL")).thenReturn(Optional.of(individual));
        when(customerMapper.toEntity(validRequest, hoChiMinh, "791234567890", individual)).thenReturn(entity);
        when(customerRepository.save(entity)).thenReturn(entity);

        CustomerEntity result = customerService.create(validRequest);

        assertNotNull(result);
        verify(customerRepository).save(entity);
    }

    @Test
    void duplicate_email() {
        when(customerRepository.existsByEmail("a@example.com")).thenReturn(true);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> customerService.create(validRequest));

        assertEquals(MessageErrorCustomer.INVLAID_EIXST_EMAIL, ex.getMessage());
        verify(customerRepository, never()).save(any());
    }

    @Test
    void duplicate_phone() {
        when(customerRepository.existsByPhone("0912345678")).thenReturn(true);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> customerService.create(validRequest));

        assertEquals(MessageErrorCustomer.INVLAID_EIXST_PHONE, ex.getMessage());
        verify(customerRepository, never()).save(any());
    }

    @Test
    void get_by_id_throw_not_exist() {
        Long id = 999L;
        when(customerRepository.findByIdAndDeletedFalse(id)).thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> customerService.getById(id));

        assertEquals(MessageErrorCustomer.NOT_FOUND_ID, ex.getMessage());
        verify(customerRepository).findByIdAndDeletedFalse(id);
    }

    @Test
    void update_success() {
        Long id = 1L;
        CustomerEntity existing = new CustomerEntity();
        when(customerRepository.findActiveByIdForUpdate(id)).thenReturn(Optional.of(existing));
        when(provinceRepository.findById("01")).thenReturn(Optional.of(haNoi));
        when(customerTypeRepository.findById("VIP")).thenReturn(Optional.of(vip));
        when(customerRepository.saveAndFlush(existing)).thenReturn(existing);

        CustomerEntity result = customerService.update(id, updateRequest);

        assertEquals(existing, result);
        verify(customerMapper).updateEntity(existing, updateRequest, haNoi, vip);
        verify(customerRepository).saveAndFlush(existing);
    }

    @Test
    void update_throw_not_exist() {
        Long id = 999L;
        when(customerRepository.findActiveByIdForUpdate(id)).thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> customerService.update(id, updateRequest));

        assertEquals(MessageErrorCustomer.NOT_FOUND_ID, ex.getMessage());
        verify(customerRepository, never()).saveAndFlush(any());
    }

    @Test
    void update_duplicate_email_of_other_customer() {
        Long id = 1L;
        when(customerRepository.findActiveByIdForUpdate(id)).thenReturn(Optional.of(new CustomerEntity()));
        when(customerRepository.existsByEmailAndIdNot("b@example.com", id)).thenReturn(true);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> customerService.update(id, updateRequest));

        assertEquals(MessageErrorCustomer.INVLAID_EIXST_EMAIL, ex.getMessage());
        verify(customerRepository, never()).saveAndFlush(any());
    }

    @Test
    void update_duplicate_phone_of_other_customer() {
        Long id = 1L;
        when(customerRepository.findActiveByIdForUpdate(id)).thenReturn(Optional.of(new CustomerEntity()));
        when(customerRepository.existsByPhoneAndIdNot("0987654321", id)).thenReturn(true);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> customerService.update(id, updateRequest));

        assertEquals(MessageErrorCustomer.INVLAID_EIXST_PHONE, ex.getMessage());
        verify(customerRepository, never()).saveAndFlush(any());
    }

    @Test
    void create_invalid_province() {
        when(provinceRepository.findById("79")).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> customerService.create(validRequest));

        assertEquals(MessageErrorCustomer.INVALID_PROVINCE, ex.getMessage());
        verify(customerRepository, never()).save(any());
    }

    @Test
    void update_invalid_province() {
        Long id = 1L;
        when(customerRepository.findActiveByIdForUpdate(id)).thenReturn(Optional.of(new CustomerEntity()));
        when(provinceRepository.findById("01")).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> customerService.update(id, updateRequest));

        assertEquals(MessageErrorCustomer.INVALID_PROVINCE, ex.getMessage());
        verify(customerRepository, never()).saveAndFlush(any());
    }

    @Test
    void create_invalid_customer_type() {
        when(provinceRepository.findById("79")).thenReturn(Optional.of(hoChiMinh));
        when(customerTypeRepository.findById("INDIVIDUAL")).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> customerService.create(validRequest));

        assertEquals(MessageErrorCustomer.INVALID_CUSTOMER_TYPE, ex.getMessage());
        verify(customerRepository, never()).save(any());
    }

    @Test
    void update_invalid_customer_type() {
        Long id = 1L;
        when(customerRepository.findActiveByIdForUpdate(id)).thenReturn(Optional.of(new CustomerEntity()));
        when(provinceRepository.findById("01")).thenReturn(Optional.of(haNoi));
        when(customerTypeRepository.findById("VIP")).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> customerService.update(id, updateRequest));

        assertEquals(MessageErrorCustomer.INVALID_CUSTOMER_TYPE, ex.getMessage());
        verify(customerRepository, never()).saveAndFlush(any());
    }

    @Test
    void duplicate_cccd() {
        when(customerRepository.existsByCccd("079203001234")).thenReturn(true);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> customerService.create(validRequest));

        assertEquals(MessageErrorCustomer.INVALID_EXIST_CCCD, ex.getMessage());
        verify(cusNoGenerator, never()).generate(any(), any(), any());
        verify(customerRepository, never()).save(any());
    }

    @Test
    void delete_marks_customer_as_deleted() {
        Long id = 1L;
        CustomerEntity existing = new CustomerEntity();
        existing.setCusNo("791234567890");
        when(customerRepository.findActiveByIdForUpdate(id)).thenReturn(Optional.of(existing));
        when(accountRepository.existsByCustomerCusNoAndAccountStatusNot("791234567890", AccountStatusEnum.CLOSED))
                .thenReturn(false);

        customerService.delete(id);

        assertTrue(existing.isDeleted());
        verify(customerRepository, never()).delete(any(CustomerEntity.class));
        verify(eventPublisher).publishEvent(new CacheKeyCustomer.ProfileChangeEvent("791234567890"));
    }

    @Test
    void delete_with_open_account_is_rejected() {
        Long id = 1L;
        CustomerEntity existing = new CustomerEntity();
        existing.setCusNo("791234567890");
        when(customerRepository.findActiveByIdForUpdate(id)).thenReturn(Optional.of(existing));
        when(accountRepository.existsByCustomerCusNoAndAccountStatusNot("791234567890", AccountStatusEnum.CLOSED))
                .thenReturn(true);

        UnprocessableEntityException ex = assertThrows(UnprocessableEntityException.class,
                () -> customerService.delete(id));

        assertEquals(MessageErrorCustomer.HAS_OPEN_ACCOUNTS, ex.getMessage());
        assertFalse(existing.isDeleted());
    }

    @Test
    void delete_missing_or_already_deleted_customer() {
        when(customerRepository.findActiveByIdForUpdate(999L)).thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> customerService.delete(999L));

        assertEquals(MessageErrorCustomer.NOT_FOUND_ID, ex.getMessage());
    }
}
