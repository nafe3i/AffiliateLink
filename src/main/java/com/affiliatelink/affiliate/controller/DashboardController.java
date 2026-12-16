package com.affiliatelink.affiliate.controller;

import com.affiliatelink.affiliate.dto.CampaignPerformance;
import com.affiliatelink.affiliate.dto.CommissionResponse;
import com.affiliatelink.affiliate.dto.ParticipationPerformance;
import com.affiliatelink.affiliate.entity.enums.CommissionStatus;
import com.affiliatelink.affiliate.service.DashboardService;
import com.affiliatelink.profile.ProfileRole;
import com.affiliatelink.security.AccessTokenClaims;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Tableaux de bord (US6). Les rôles sont exigés par SecurityConfig ; l'identité vient du token :
 * aucun id de publisher ou d'advertiser n'est accepté dans l'URL.
 */
@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    // Publisher : ses participations.
    @GetMapping("/participations")
    public ResponseEntity<Page<ParticipationPerformance>> participations(
            @AuthenticationPrincipal AccessTokenClaims caller,
            @PageableDefault(size = 10, sort = "id", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(dashboardService.publisherParticipations(caller.profileId(), pageable));
    }

    // Advertiser : ses campagnes.
    @GetMapping("/campaigns")
    public ResponseEntity<Page<CampaignPerformance>> campaigns(
            @AuthenticationPrincipal AccessTokenClaims caller,
            @PageableDefault(size = 10, sort = "id", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(dashboardService.advertiserCampaigns(caller.profileId(), pageable));
    }

    // Advertiser : une de ses campagnes (403 si c'est celle d'un autre).
    @GetMapping("/campaigns/{campaignId}")
    public ResponseEntity<CampaignPerformance> campaign(
            @AuthenticationPrincipal AccessTokenClaims caller,
            @PathVariable Long campaignId
    ) {
        return ResponseEntity.ok(dashboardService.advertiserCampaign(caller.profileId(), campaignId));
    }

    // Publisher : ses commissions ; advertiser : celles de ses campagnes. Filtre ?status= facultatif.
    @GetMapping("/commissions")
    public ResponseEntity<Page<CommissionResponse>> commissions(
            @AuthenticationPrincipal AccessTokenClaims caller,
            @RequestParam(required = false) CommissionStatus status,
            @PageableDefault(size = 10, sort = "id", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        Page<CommissionResponse> page = caller.role() == ProfileRole.PUBLISHER
                ? dashboardService.publisherCommissions(caller.profileId(), status, pageable)
                : dashboardService.advertiserCommissions(caller.profileId(), status, pageable);
        return ResponseEntity.ok(page);
    }
}
