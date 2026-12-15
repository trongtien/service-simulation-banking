package com.site.corebanking.core.repositories;

import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import com.site.corebanking.core.entities.ProvinceEntity;
import com.site.corebanking.core.enums.RegionEnum;

public interface SummaryCustomerByProvinceRepository extends Repository<ProvinceEntity, String> {
    public interface ProvinceCustomerView {
        RegionEnum getRegion();

        String getProvinceCode();

        String getProvinceName();

        long getCustomerCount();
    }

    @Query(value = """
            SELECT 		provinces.
                        code as provinceCode,
                        provinces.name as provinceName,
                        provinces.region,
                        count(customers.id) as customerCount
            FROM 		provinces
            LEFT JOIN 	customers
               ON 		provinces.code  = customers.province_code
               AND 	    customers.is_deleted = false
            GROUP BY 	provinces.code, provinces.name, provinces.region
            ORDER BY    customerCount DESC
            """, nativeQuery = true)

    List<ProvinceCustomerView> get();

    default List<ProvinceCustomerView> execute() {
        return get();
    }
}
