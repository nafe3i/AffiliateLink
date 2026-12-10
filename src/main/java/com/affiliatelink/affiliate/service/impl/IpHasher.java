package com.affiliatelink.affiliate.service.impl;

import com.affiliatelink.affiliate.config.ClickProperties;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;

/**
 * Transforme une adresse IP en empreinte (US2 : « aucune adresse IP n'est stockée en clair »).
 *
 * <h2>Pourquoi hacher et pas chiffrer ?</h2>
 * <p>Un chiffrement est réversible (avec la clé, on retrouve l'IP). Un hachage est à SENS UNIQUE :
 * impossible de revenir à l'IP. Mais deux IP identiques donnent la même empreinte : on peut donc
 * toujours COMPARER, et c'est tout ce dont la règle des 10 minutes a besoin.</p>
 *
 * <h2>Pourquoi un HMAC et pas un simple SHA-256 ?</h2>
 * <p>Il n'existe qu'environ 4 milliards d'adresses IPv4. Un attaquant qui vole la base peut
 * calculer le SHA-256 de TOUTES en quelques minutes et retrouver chaque IP (attaque par force brute).
 * Le HMAC-SHA256 mélange l'IP avec une CLÉ SECRÈTE (un « pepper ») gardée hors de la base
 * (variable d'environnement) : sans la clé, les empreintes volées sont inexploitables.</p>
 *
 * <h2>Le résultat</h2>
 * <p>HMAC-SHA256 produit 32 octets, écrits en hexadécimal (2 caractères par octet) :
 * toujours 64 caractères, d'où {@code AffiliateClick.IP_HASH_LENGTH = 64} et VARCHAR(64) en base.</p>
 *
 * <p>Classe package-private (pas de {@code public}) : seul ClickServiceImpl, dans le même paquet,
 * s'en sert. On n'expose que le nécessaire (encapsulation).</p>
 */
@Component
class IpHasher {

    private static final String ALGORITHM = "HmacSHA256";

    /** Clé trop courte = HMAC affaibli : on exige au moins 256 bits (32 caractères). */
    private static final int MIN_SECRET_LENGTH = 32;

    private final SecretKeySpec key;

    IpHasher(ClickProperties properties) {
        String secret = properties.ipHashSecret();
        // « Fail fast » : on refuse de DÉMARRER plutôt que de hacher avec une clé vide ou faible.
        if (secret == null || secret.length() < MIN_SECRET_LENGTH) {
            throw new IllegalStateException(
                    "IP_HASH_SECRET must be set (at least " + MIN_SECRET_LENGTH + " characters)");
        }
        this.key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM);
    }

    /**
     * @param ipAddress adresse IP du visiteur, en clair (elle n'est JAMAIS enregistrée ni loggée)
     * @return empreinte hexadécimale de 64 caractères
     */
    String hash(String ipAddress) {
        try {
            // Un objet Mac n'est pas thread-safe : on en crée un par appel (opération légère).
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(key);
            byte[] digest = mac.doFinal(ipAddress.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException e) {
            // HmacSHA256 est garanti dans toute JVM : ce cas signale une JVM cassée (500).
            throw new IllegalStateException("HmacSHA256 not available", e);
        }
    }
}
