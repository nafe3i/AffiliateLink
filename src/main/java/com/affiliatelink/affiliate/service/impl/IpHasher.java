package com.affiliatelink.affiliate.service.impl;

import com.affiliatelink.affiliate.config.ClickProperties;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;


@Component
class IpHasher {

    private static final String ALGORITHM = "HmacSHA256";

    private static final int MIN_SECRET_LENGTH = 32;

    private final SecretKeySpec key;

    IpHasher(ClickProperties properties) {
        String secret = properties.ipHashSecret();
        if (secret == null || secret.length() < MIN_SECRET_LENGTH) {
            throw new IllegalStateException(
                    "IP_HASH_SECRET must be set (at least " + MIN_SECRET_LENGTH + " characters)");
        }
        this.key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM);
    }

    String hash(String ipAddress) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(key);
            byte[] digest = mac.doFinal(ipAddress.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 not available", e);
        }
    }
}
