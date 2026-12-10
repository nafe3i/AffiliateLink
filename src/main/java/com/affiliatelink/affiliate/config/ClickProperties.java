package com.affiliatelink.affiliate.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Réglages des clics (US2), liés aux clés "affiliatelink.click.*" de application.properties.
 *
 * <p><b>@ConfigurationProperties</b> : Spring lit les propriétés qui commencent par le préfixe
 * et remplit ce record (même mécanisme que JwtProperties). Le nom Java en camelCase
 * correspond au nom en kebab-case du fichier : ipHashSecret &lt;- ip-hash-secret.</p>
 *
 * <p><b>Pourquoi en configuration et pas en dur dans le code ?</b>
 * <ul>
 *   <li>le secret ne doit JAMAIS être dans le dépôt Git : il vient d'une variable
 *       d'environnement (IP_HASH_SECRET), comme JWT_SECRET ;</li>
 *   <li>la fenêtre de 10 minutes est une règle métier : on peut la changer sans recompiler.
 *       Spring convertit tout seul "10m" en {@link Duration}.</li>
 * </ul></p>
 *
 * @param ipHashSecret   clé secrète du HMAC qui hache les adresses IP (au moins 32 caractères)
 * @param billableWindow durée pendant laquelle un 2e clic (même IP, même lien) n'est pas facturable
 */
@ConfigurationProperties(prefix = "affiliatelink.click")
public record ClickProperties(String ipHashSecret, Duration billableWindow) {
}
