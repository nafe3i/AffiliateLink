package com.affiliatelink.affiliate.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Réglages des clics (US2), liés aux clés "affiliatelink.click.*" de application.properties.
 *
 * <p><b>@ConfigurationProperties</b> : Spring lit les propriétés qui commencent par le préfixe
 * et remplit ce record (même mécanisme que JwtProperties). Le nom Java en camelCase
 * correspond au nom en kebab-case du fichier : ipHashSecret &lt;- ip-hash-secret.</p>
 *
 * <p><b>@Validated</b> (brief 3, US1) : juste après avoir rempli le record, Spring vérifie les
 * contraintes Bean Validation (@NotBlank, @Size...). Une valeur absente ou invalide fait
 * <b>échouer le démarrage</b> (fail-fast) avec un message qui nomme la clé fautive,
 * au lieu d'un plantage plus tard, au premier clic d'un visiteur.</p>
 *
 * @param ipHashSecret   clé secrète du HMAC qui hache les adresses IP (au moins 32 caractères),
 *                       fournie par la variable d'environnement IP_HASH_SECRET
 * @param billableWindow durée pendant laquelle un 2e clic (même IP, même lien) n'est pas facturable
 */
@Validated
@ConfigurationProperties(prefix = "affiliatelink.click")
public record ClickProperties(

        // 32 caractères minimum : une clé HMAC courte se devine par force brute.
        // Cette règle vivait avant dans IpHasher ; elle est maintenant ici, au même endroit que la clé.
        @NotBlank @Size(min = 32) String ipHashSecret,

        // Une fenêtre nulle ou négative rendrait tous les clics facturables : on l'interdit.
        @NotNull @DurationMin(seconds = 1) Duration billableWindow) {
}
