package com.affiliatelink.affiliate.service;

import com.affiliatelink.affiliate.dto.CommissionResponse;
import com.affiliatelink.affiliate.entity.AffiliateClick;
import com.affiliatelink.affiliate.entity.Commission;
import com.affiliatelink.affiliate.entity.Conversion;
import com.affiliatelink.offre.CampaignInfo;

import java.util.Optional;

/**
 * Création des commissions et prélèvement sur le budget de la campagne (US4).
 *
 * <p>Appelé à l'intérieur de la transaction de l'appelant (clic ou postback) :
 * commission et prélèvement sont validés ou annulés ensemble.</p>
 */
public interface CommissionService {

    /**
     * CPC : commission d'un clic facturable.
     *
     * @return vide si le budget restant ne couvre pas la commission (le visiteur est
     *         quand même redirigé : on ne lui fait pas payer l'épuisement du budget)
     */
    Optional<Commission> createForClick(AffiliateClick click, Long publisherId, CampaignInfo campaign);

    /**
     * CPL / CPA : commission d'une conversion déclarée.
     *
     * @return vide seulement si le montant calculé est nul (pourcentage d'une vente minuscule)
     * @throws com.affiliatelink.common.exception.affiliate.BudgetExhaustedException budget insuffisant (409)
     */
    Optional<Commission> createForConversion(Conversion conversion, Long publisherId, CampaignInfo campaign);

    /** La commission d'une conversion, s'il y en a une (renvoi idempotent du postback). */
    Optional<Commission> findForConversion(Long conversionId);

    /**
     * US5 : l'advertiser de la campagne valide une commission en attente.
     *
     * @throws com.affiliatelink.common.exception.affiliate.CommissionNotFoundException       404
     * @throws org.springframework.security.access.AccessDeniedException                      403, pas sa campagne
     * @throws com.affiliatelink.common.exception.affiliate.CommissionAlreadyDecidedException 409
     */
    CommissionResponse validate(Long advertiserId, Long commissionId);

    /**
     * US5 : l'advertiser de la campagne refuse une commission en attente, avec un motif.
     * Le montant est rendu au budget de la campagne.
     */
    CommissionResponse reject(Long advertiserId, Long commissionId, String reason);
}
