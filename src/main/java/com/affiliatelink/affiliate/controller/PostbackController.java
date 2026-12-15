package com.affiliatelink.affiliate.controller;

import com.affiliatelink.affiliate.dto.ConversionResponse;
import com.affiliatelink.affiliate.dto.PostbackRequest;
import com.affiliatelink.affiliate.dto.PostbackResult;
import com.affiliatelink.affiliate.service.PostbackService;
import com.affiliatelink.security.AccessTokenClaims;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/postbacks")
@RequiredArgsConstructor
public class PostbackController {

    private final PostbackService postbackService;

    // Le rôle ADVERTISER est exigé par SecurityConfig (403 sinon).
    // La marque vient du token, jamais du corps de la requête (anti-IDOR).
    @PostMapping
    public ResponseEntity<ConversionResponse> declareConversion(
            @AuthenticationPrincipal AccessTokenClaims caller,
            @Valid @RequestBody PostbackRequest request
    ) {
        PostbackResult result = postbackService.declareConversion(caller.profileId(), request);

        // 201 : conversion créée. 200 : la même déclaration était déjà enregistrée.
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result.conversion());
    }
}
