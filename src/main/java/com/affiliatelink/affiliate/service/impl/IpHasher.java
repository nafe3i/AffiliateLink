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

    private final SecretKeySpec key;

    // Brief 3, US1 : la longueur minimale du secret est validée dans ClickProperties (@Size(min = 32)).
    // Si on arrive ici, la configuration a déjà été vérifiée au démarrage.
    IpHasher(ClickProperties properties) {
        this.key = new SecretKeySpec(properties.ipHashSecret().getBytes(StandardCharsets.UTF_8), ALGORITHM);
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
