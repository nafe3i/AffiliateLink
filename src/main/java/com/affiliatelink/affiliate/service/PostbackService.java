package com.affiliatelink.affiliate.service;

import com.affiliatelink.affiliate.dto.PostbackRequest;
import com.affiliatelink.affiliate.dto.PostbackResult;

public interface PostbackService {

    /**
     * Enregistre une vente ou une inscription déclarée par une marque.
     *
     * @param advertiserId la marque qui déclare (issue du token, jamais de la requête)
     */
    PostbackResult declareConversion(Long advertiserId, PostbackRequest request);
}
