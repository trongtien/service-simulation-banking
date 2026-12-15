package com.site.corebanking.core.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.site.corebanking.core.repositories.CustomerRepository;

@ExtendWith(MockitoExtension.class)
class CusNoGeneratorTest {
    @Mock
    private CustomerRepository customerRepository;

    @InjectMocks
    private CusNoGenerator cusNoGenerator;

    @Test
    void cus_no_is_province_code_plus_10_digits() {
        String cusNo = cusNoGenerator.generate("079203001234", "0912345678", "79");

        assertThat(cusNo).matches("^79\\d{10}$");
    }

    @Test
    void same_customer_data_gives_unpredictable_cus_no() {
        Set<String> cusNos = new HashSet<>();
        for (int i = 0; i < 20; i++) {
            cusNos.add(cusNoGenerator.generate("079203001234", "0912345678", "01"));
        }

        assertThat(cusNos).hasSize(20).allMatch(cusNo -> cusNo.startsWith("01"));
    }

    @Test
    void retries_when_cus_no_already_taken() {
        when(customerRepository.existsByCusNo(anyString())).thenReturn(true, true, false);

        String cusNo = cusNoGenerator.generate("079203001234", "0912345678", "79");

        assertThat(cusNo).matches("^79\\d{10}$");
        verify(customerRepository, times(3)).existsByCusNo(anyString());
    }

    @Test
    void gives_up_after_max_attempts() {
        when(customerRepository.existsByCusNo(anyString())).thenReturn(true);

        assertThrows(IllegalStateException.class, () -> cusNoGenerator.generate("079203001234", "0912345678", "79"));
        verify(customerRepository, times(CusNoGenerator.MAX_ATTEMPTS)).existsByCusNo(anyString());
    }
}
