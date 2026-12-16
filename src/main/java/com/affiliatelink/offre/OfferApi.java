package com.affiliatelink.offre;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface OfferApi {
    CampaignInfo getCampaign(Long campaignId);
    void requiredActiveCampaign(Long campaignId);

    /** Campagnes d'un advertiser, paginées (US6 : tableau de bord de l'advertiser). */
    Page<CampaignInfo> getAdvertiserCampaigns(Long advertiserId, Pageable pageable);
}