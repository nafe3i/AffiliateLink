package com.affiliatelink.affiliate.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Limite de débit du postback (US7), clés "affiliatelink.postback.rate-limit.*".
 *
 * <p>Brief 3, US1 : les vérifications écrites à la main dans le constructeur compact
 * (if ... throw IllegalArgumentException) sont remplacées par des contraintes déclaratives.
 * Même effet (démarrage refusé), mais la règle se lit sur le champ et le message
 * d'erreur de Spring Boot nomme la clé et la valeur reçue.</p>
 *
 * @param maxRequests nombre de déclarations acceptées par advertiser et par fenêtre
 * @param window      durée de la fenêtre (1 minute dans le brief)
 */
@Validated
@ConfigurationProperties(prefix = "affiliatelink.postback.rate-limit")
public record PostbackRateLimitProperties(

        @Min(1) int maxRequests,

        @NotNull @DurationMin(seconds = 1) Duration window) {
}
