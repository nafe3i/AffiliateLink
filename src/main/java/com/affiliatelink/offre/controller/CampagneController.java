package com.affiliatelink.offre.controller;

import com.affiliatelink.offre.dto.CampagneResponse;
import com.affiliatelink.offre.dto.CampagneStats;
import com.affiliatelink.offre.dto.CreateCampagneRequest;
import com.affiliatelink.offre.dto.UpdateCampagneStatusRequest;
import com.affiliatelink.offre.entity.Campagne;
import com.affiliatelink.offre.entity.enums.CampagneStatus;
import com.affiliatelink.offre.service.CampagneService;

import com.affiliatelink.profile.ProfileRole;
import com.affiliatelink.security.AccessTokenClaims;
import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.query.Param;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
@RestController
public class CampagneController {

    private final CampagneService campagneService;

    public CampagneController(CampagneService campagneService) {
        this.campagneService = campagneService;
    }

    // Création d'une campagne pour une offre
    @PostMapping("/api/offres/{offreId}/campaigns")
    public ResponseEntity<CampagneResponse> createCampagne(
            @PathVariable Long offreId,
            @AuthenticationPrincipal AccessTokenClaims caller,
            @Valid @RequestBody CreateCampagneRequest request
    ) {
        CampagneResponse response =
                campagneService.createCampagne(offreId, caller.profileId(), request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // Modification du statut d'une campagne
    @PatchMapping("/api/campaigns/{id}/status")
    public ResponseEntity<Void> changerStatut(
            @PathVariable Long id,
            @AuthenticationPrincipal AccessTokenClaims caller,
            @Valid @RequestBody UpdateCampagneStatusRequest request
    ) {
        campagneService.changerStatut(
                id,
                caller.profileId(),
                request.status()
        );

        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/campaigns")
    public ResponseEntity<Page<CampagneResponse>> listerCampagnes(
            @AuthenticationPrincipal AccessTokenClaims caller,
            @RequestParam(required = false) CampagneStatus status,
            @PageableDefault(
                    size = 10,
                    sort = "id",
                    direction = Sort.Direction.DESC
            ) Pageable pageable
    ) {
        // L'admin supervise tout ; un advertiser ne voit que ses propres campagnes.
        Long ownerFilter = caller.role() == ProfileRole.ADMIN ? null : caller.profileId();
        return ResponseEntity.ok(
                campagneService.listerCampagnes(ownerFilter, status, pageable)
        );
    }


//    @GetMapping("/api/campaigns")
//    public ResponseEntity<List<CampagneStats>> getCampgness(@RequestParam("advertiserId")Long advertiserId){
//
//    }
}