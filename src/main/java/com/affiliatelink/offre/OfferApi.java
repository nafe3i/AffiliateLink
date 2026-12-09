package com.affiliatelink.offre;

public interface OfferApi {
    CampaignInfo getCampaign(Long campaignId);
    void requiredActiveCampaign(Long campaignId);}