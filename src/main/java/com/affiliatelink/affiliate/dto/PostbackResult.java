package com.affiliatelink.affiliate.dto;

/**
 * Résultat interne du service : le contrôleur en déduit 201 (créée) ou 200 (déjà enregistrée).
 * Seule la conversion est envoyée au client.
 */
public record PostbackResult(ConversionResponse conversion, boolean created) {
}
