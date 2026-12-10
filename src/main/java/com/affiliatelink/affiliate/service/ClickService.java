package com.affiliatelink.affiliate.service;

import java.net.URI;

/**
 * Cas d'utilisation des clics (US2).
 *
 * <p>Implémentation : {@link com.affiliatelink.affiliate.service.impl.ClickServiceImpl}.</p>
 */
public interface ClickService {

    /**
     * Enregistre le clic d'un visiteur sur un lien d'affiliation et calcule où le rediriger.
     *
     * @param affiliateCode code présent dans le lien (/r/{code})
     * @param ipAddress     IP du visiteur, en clair : seule son empreinte HMAC est enregistrée
     * @return page de destination de l'offre, avec {@code aff_click_id} en paramètre
     * @throws com.affiliatelink.common.exception.affiliate.AffiliateLinkNotFoundException
     *         code inconnu, participation ou campagne non active (404)
     */
    URI registerClick(String affiliateCode, String ipAddress);
}
