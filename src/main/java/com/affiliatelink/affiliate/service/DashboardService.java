package com.affiliatelink.affiliate.service;

import com.affiliatelink.affiliate.dto.CampaignPerformance;
import com.affiliatelink.affiliate.dto.CommissionResponse;
import com.affiliatelink.affiliate.dto.ParticipationPerformance;
import com.affiliatelink.affiliate.entity.enums.CommissionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Tableaux de bord (US6) : lecture seule, chacun ne voit que ses propres données.
 * Les identifiants viennent toujours du token, jamais de la requête.
 */
public interface DashboardService {

    /** Publisher : ses participations, avec clics, conversions et gains par statut. */
    Page<ParticipationPerformance> publisherParticipations(Long publisherId, Pageable pageable);

    /** Advertiser : ses campagnes, avec clics, conversions, commissions et budget. */
    Page<CampaignPerformance> advertiserCampaigns(Long advertiserId, Pageable pageable);

    /**
     * Advertiser : une de ses campagnes.
     *
     * @throws org.springframework.security.access.AccessDeniedException 403, campagne d'un autre advertiser
     */
    CampaignPerformance advertiserCampaign(Long advertiserId, Long campaignId);

    /** Publisher : ses commissions (statut et motif de refus), filtre facultatif par statut. */
    Page<CommissionResponse> publisherCommissions(Long publisherId, CommissionStatus status, Pageable pageable);

    /** Advertiser : les commissions de ses campagnes (à valider ou refuser). */
    Page<CommissionResponse> advertiserCommissions(Long advertiserId, CommissionStatus status, Pageable pageable);
}
