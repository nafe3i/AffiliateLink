package com.affiliatelink.affiliate.config;

import jakarta.validation.constraints.NotNull;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Réglages du postback (US3), liés aux clés "affiliatelink.postback.*" de application.properties.
 *
 * <p>@Validated : voir {@link ClickProperties}. Sans fenêtre d'attribution, aucune vente ne
 * pourrait être attribuée : l'application refuse de démarrer.</p>
 *
 * @param attributionWindow âge maximal d'un clic pour qu'une vente lui soit attribuée (30 jours dans le brief)
 */
@Validated
@ConfigurationProperties(prefix = "affiliatelink.postback")
public record PostbackProperties(

        @NotNull @DurationMin(seconds = 1) Duration attributionWindow) {
}
