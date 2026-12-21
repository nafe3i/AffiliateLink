package com.affiliatelink.affiliate.service.impl;

import com.affiliatelink.affiliate.dto.ParticipationResponse;
import com.affiliatelink.affiliate.entity.Participation;
import com.affiliatelink.affiliate.mapper.ParticipationMapper;
import com.affiliatelink.affiliate.repository.ParticipationRepository;
import com.affiliatelink.affiliate.service.ParticipationService;
import com.affiliatelink.common.exception.affiliate.ParticipationAlreadyExistsException;
import com.affiliatelink.offre.OfferApi;
import com.affiliatelink.profile.ProfileApi;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ParticipationServiceImpl implements ParticipationService {

    private static final Logger log = LoggerFactory.getLogger(ParticipationServiceImpl.class);

    // Une collision de code est astronomiquement improbable :
    // 5 échecs de suite signalent une anomalie, pas une malchance.
    private static final int MAX_CODE_ATTEMPTS = 5;

    private final ProfileApi profileApi;
    private final OfferApi offerApi;
    private final ParticipationRepository participationRepository;
    private final ParticipationMapper participationMapper;

    @Override
    @Transactional
    public ParticipationResponse rejoindreCampagne(Long campaignId, Long publisherId) {

        // Qui demande ? puis : quoi ? (chaque appel lève son exception 404 / 409)
        profileApi.requiredActivePublisher(publisherId);
        offerApi.requiredActiveCampaign(campaignId);

        // Une seule participation par campagne (la contrainte UNIQUE de V9 reste le filet).
        if (participationRepository.existsByPublisherIdAndCampaignId(publisherId, campaignId)) {
            throw new ParticipationAlreadyExistsException(
                    "Le publisher participe déjà à cette campagne"
            );
        }

        String affiliateCode = generateUniqueAffiliateCode();

        Participation saved = participationRepository.save(
                new Participation(publisherId, campaignId, affiliateCode)
        );

        // Brief 3 : un publisher qui rejoint une campagne est un moment clé (son lien existe désormais).
        // Le code d'affiliation n'est pas écrit : il est public de toute façon, mais l'id suffit à le retrouver.
        log.info("Participation created participationId={} campaignId={} publisherId={}",
                saved.getId(), campaignId, publisherId);

        return participationMapper.toResponse(saved);
    }

    private String generateUniqueAffiliateCode() {
        for (int attempt = 1; attempt <= MAX_CODE_ATTEMPTS; attempt++) {
            String code = UUID.randomUUID().toString()
                    .replace("-", "")
                    .substring(0, Participation.AFFILIATE_CODE_LENGTH);
            if (!participationRepository.existsByAffiliateCode(code)) {
                return code;
            }
        }
        throw new IllegalStateException("Impossible de générer un code d'affiliation unique");
    }
}
