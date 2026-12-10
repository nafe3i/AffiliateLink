package com.affiliatelink.common.exception.affiliate;

import com.affiliatelink.common.exception.ResourceNotFoundException;

/**
 * Le lien d'affiliation ne mène nulle part (US2) -> 404 AFFILIATE_LINK_NOT_FOUND.
 *
 * <p>Deux situations :
 * <ul>
 *   <li>le code n'existe pas (scénario 2.1, ligne 2) ;</li>
 *   <li>le lien existe, mais sa participation ou sa campagne n'est plus active
 *       (critère « un lien dont la campagne n'est plus active ne redirige plus »).</li>
 * </ul></p>
 *
 * <p><b>Pourquoi 404 et pas 409 pour une campagne inactive ?</b> Le visiteur n'a pas de compte et
 * ne peut rien « corriger » : pour lui, le lien ne mène simplement plus à rien. 409 (conflit) sert
 * quand le CLIENT peut agir sur l'état. Alternative défendable : 410 Gone (« a existé, n'existe
 * plus »), mais 404 est plus discret et réutilise la catégorie existante sans nouveau handler.</p>
 */
public class AffiliateLinkNotFoundException extends ResourceNotFoundException {

    public AffiliateLinkNotFoundException(String message) {
        super("AFFILIATE_LINK_NOT_FOUND", message);
    }
}
