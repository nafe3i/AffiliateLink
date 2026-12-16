package com.affiliatelink.affiliate.repository.projection;

/**
 * Résultat d'agrégation (US6) : clics d'une participation ou d'une campagne.
 *
 * @param groupId  id de la participation ou de la campagne (selon la requête)
 * @param total    tous les clics
 * @param billable clics facturables
 */
public record ClickCount(Long groupId, Long total, Long billable) {
}
