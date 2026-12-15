package com.site.corebanking.core.services;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import com.site.corebanking.core.entities.CustomerEntity;
import com.site.corebanking.core.enums.RegionEnum;
import com.site.corebanking.core.repositories.CustomerRepository;
import com.site.corebanking.core.repositories.CustomerTypeRepository;
import com.site.corebanking.core.repositories.ProvinceRepository;

@DataJpaTest
class SpecificationBuilderTest {

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private ProvinceRepository provinceRepository;

    @Autowired
    private CustomerTypeRepository customerTypeRepository;

    @Autowired
    private EntityManager entityManager;

    @BeforeEach
    void setUp() {
        customerRepository.save(customer(1, "Alice Nguyen", "01", "12 Hang Bac"));
        customerRepository.save(customer(2, "Bob Tran", "79", null));
        customerRepository.save(customer(3, "Carol Le", "01", null));
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void empty_values_are_skipped() {
        assertThat(names(SpecificationBuilder.<CustomerEntity>builder()
                .equal("cusNo", null)
                .like("fullName", "   ")
                .in("province.code", List.of())
                .anyOf(or -> or.equal("cccd", null))
                .build()))
                .containsExactly("Alice Nguyen", "Bob Tran", "Carol Le");
    }

    @Test
    void comparison_operators() {
        assertThat(names(builder().notEqual("province.code", "01").build())).containsExactly("Bob Tran");
        assertThat(names(builder().gt("fullName", "Bob Tran").build())).containsExactly("Carol Le");
        assertThat(names(builder().gte("fullName", "Bob Tran").build())).containsExactly("Bob Tran", "Carol Le");
        assertThat(names(builder().lt("fullName", "Bob Tran").build())).containsExactly("Alice Nguyen");
        assertThat(names(builder().between("fullName", "Alice Nguyen", "Bob Tran").build()))
                .containsExactly("Alice Nguyen", "Bob Tran");
    }

    @Test
    void like_in_and_null_operators() {
        assertThat(names(builder().like("fullName", " TRAN ").build())).containsExactly("Bob Tran");
        assertThat(names(builder().notLike("fullName", "an").build())).containsExactly("Alice Nguyen", "Carol Le");
        assertThat(names(builder().in("province.code", List.of("79")).build())).containsExactly("Bob Tran");
        assertThat(names(builder().notIn("province.code", List.of("79")).build()))
                .containsExactly("Alice Nguyen", "Carol Le");
        assertThat(names(builder().isNull("address").build())).containsExactly("Bob Tran", "Carol Le");
        assertThat(names(builder().isNotNull("address").build())).containsExactly("Alice Nguyen");
    }

    @Test
    void or_groups_and_custom_specifications_combine_with_and() {
        // (fullName LIKE '%alice%' OR region = SOUTH) AND cusNo <> '010000000001'
        Specification<CustomerEntity> notAlice = (root, query, cb) -> cb.notEqual(root.get("cusNo"), "010000000001");

        assertThat(names(builder()
                .anyOf(or -> or.like("fullName", "alice").equal("province.region", RegionEnum.SOUTH))
                .build()))
                .containsExactly("Alice Nguyen", "Bob Tran");
        assertThat(names(builder()
                .anyOf(or -> or.like("fullName", "alice").equal("province.region", RegionEnum.SOUTH))
                .and(notAlice)
                .build()))
                .containsExactly("Bob Tran");
        assertThat(names(builder().likeAny("carol", "fullName", "email").build())).containsExactly("Carol Le");
    }

    private static SpecificationBuilder<CustomerEntity> builder() {
        return SpecificationBuilder.builder();
    }

    private List<String> names(Specification<CustomerEntity> specification) {
        return customerRepository.findAll(specification, Sort.by("fullName")).stream()
                .map(CustomerEntity::getFullName)
                .toList();
    }

    private CustomerEntity customer(int i, String fullName, String provinceCode, String address) {
        CustomerEntity customer = new CustomerEntity();
        customer.setFullName(fullName);
        customer.setEmail("spec" + i + "@example.com");
        customer.setPhone("091000000" + i);
        customer.setCccd("07920400000" + i);
        customer.setCusNo(provinceCode + "000000000" + i);
        customer.setAddress(address);
        customer.setProvince(provinceRepository.getReferenceById(provinceCode));
        customer.setCustomerType(customerTypeRepository.getReferenceById("INDIVIDUAL"));
        return customer;
    }
}
