package com.site.corebanking.core.services;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;

import org.springframework.stereotype.Component;

import com.site.corebanking.core.repositories.CustomerRepository;

import lombok.RequiredArgsConstructor;

/**
 *
 * SHA-256
 * Băm cccd, sdt -> 10 số cuối
 * Sinh mã khách hàng 12 chữ số: [mã tỉnh 2 số][10 số ngẫu nhiên], vd 79 +
 * 4821390756.
 *
 */
@Component
@RequiredArgsConstructor
public class CusNoGenerator {

    static final int MAX_ATTEMPTS = 5;
    private static final int RANDOM_DIGITS = 10;
    private static final BigInteger RANDOM_RANGE = BigInteger.TEN.pow(RANDOM_DIGITS);
    private static final int SALT_BYTES = 16;

    private final CustomerRepository customerRepository;
    private final SecureRandom random = new SecureRandom();

    public String generate(String cccd, String phone, String provinceCode) {
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            String cusNo = provinceCode + randomDigits(cccd, phone);
            if (!customerRepository.existsByCusNo(cusNo)) {
                return cusNo;
            }
        }
        throw new IllegalStateException(
                "Could not generate a unique customer number after " + MAX_ATTEMPTS + " attempts");
    }

    private String randomDigits(String cccd, String phone) {
        byte[] salt = new byte[SALT_BYTES];
        random.nextBytes(salt);

        MessageDigest sha256 = sha256();
        sha256.update((cccd + '|' + phone + '|').getBytes(StandardCharsets.UTF_8));
        sha256.update(salt);

        BigInteger value = new BigInteger(1, sha256.digest()).mod(RANDOM_RANGE);
        return String.format("%0" + RANDOM_DIGITS + "d", value);
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e); // mọi JVM đều bắt buộc có SHA-256
        }
    }
}
