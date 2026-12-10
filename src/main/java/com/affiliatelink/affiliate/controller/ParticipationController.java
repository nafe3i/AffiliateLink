package com.affiliatelink.affiliate.controller;

import com.affiliatelink.affiliate.dto.ParticipationResponse;
import com.affiliatelink.affiliate.service.ParticipationService;
import com.affiliatelink.security.AccessTokenClaims;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/campaigns")
@RequiredArgsConstructor
public class ParticipationController {

    private final ParticipationService participationService;

    // Le rôle PUBLISHER est exigé par SecurityConfig (403 sinon).
    // Le publisher vient du token, jamais de la requête (anti-IDOR).
    @PostMapping("/{campaignId}/participations")
    public ResponseEntity<ParticipationResponse> rejoindreCampagne(
            @PathVariable Long campaignId,
            @AuthenticationPrincipal AccessTokenClaims caller
    ) {
        ParticipationResponse response =
                participationService.rejoindreCampagne(campaignId, caller.profileId());

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }
}
