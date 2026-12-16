package com.affiliatelink.affiliate.controller;

import com.affiliatelink.affiliate.dto.CommissionResponse;
import com.affiliatelink.affiliate.dto.RejectCommissionRequest;
import com.affiliatelink.affiliate.service.CommissionService;
import com.affiliatelink.security.AccessTokenClaims;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/commissions")
@RequiredArgsConstructor
public class CommissionController {

    private final CommissionService commissionService;

    // Le rôle ADVERTISER est exigé par SecurityConfig ; la propriété est vérifiée dans le service.
    @PatchMapping("/{id}/validate")
    public ResponseEntity<CommissionResponse> validate(
            @AuthenticationPrincipal AccessTokenClaims caller,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(commissionService.validate(caller.profileId(), id));
    }

    @PatchMapping("/{id}/reject")
    public ResponseEntity<CommissionResponse> reject(
            @AuthenticationPrincipal AccessTokenClaims caller,
            @PathVariable Long id,
            @Valid @RequestBody RejectCommissionRequest request
    ) {
        return ResponseEntity.ok(commissionService.reject(caller.profileId(), id, request.reason()));
    }
}
