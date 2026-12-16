package com.affiliatelink.affiliate.repository.projection;

/**
 * Résultat d'agrégation (US6) : conversions d'une participation ou d'une campagne.
 *
 * @param groupId id de la participation ou de la campagne (selon la requête)
 */
public record ConversionCount(Long groupId, Long total) {
}
