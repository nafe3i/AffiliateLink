package com.affiliatelink.affiliate.service;

import com.affiliatelink.affiliate.dto.ParticipationResponse;


public interface ParticipationService {

    ParticipationResponse rejoindreCampagne(Long campaignId, Long publisherId);
}