package com.restaurantqr.qr.service;

import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.stereotype.Component;

/**
 * Creates 22-character tokens from 128 random bits. SecureRandom matters here: values from
 * java.util.Random can be predicted after seeing a few of them.
 */
@Component
public class QrTokenGenerator {

    private final SecureRandom random = new SecureRandom();

    public String generate() {
        byte[] bytes = new byte[16];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
