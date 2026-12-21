
package com.affiliatelink.offre.service.impl;

import com.affiliatelink.common.exception.offre.*;
import com.affiliatelink.offre.service.CampagneService;

import com.affiliatelink.offre.CampaignActivated;
import com.affiliatelink.offre.CampaignDeactivated;
import com.affiliatelink.offre.CampaignInfo;
import com.affiliatelink.offre.OfferApi;
import com.affiliatelink.offre.dto.CampagneResponse;
import com.affiliatelink.offre.dto.CreateCampagneRequest;
import com.affiliatelink.offre.entity.Campagne;
import com.affiliatelink.offre.entity.Offre;
import com.affiliatelink.offre.entity.enums.CampagneStatus;
import com.affiliatelink.offre.mapper.CampagneMapper;
import com.affiliatelink.offre.observability.CausePause;
import com.affiliatelink.offre.observability.OffreMetrics;
import com.affiliatelink.offre.repository.CampagneRepository;
import com.affiliatelink.offre.repository.OffreRepository;
import com.affiliatelink.profile.ProfileApi;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class CampagneServiceImpl implements CampagneService, OfferApi {

    private static final Logger log =
            LoggerFactory.getLogger(CampagneServiceImpl.class);

    private final CampagneMapper campagneMapper;
    private final CampagneRepository campagneRepository;
    private final OffreRepository offreRepository;
    private final ProfileApi profileApi;
    private final ApplicationEventPublisher eventPublisher;
    private final OffreMetrics metrics;

    public CampagneServiceImpl(
            CampagneRepository campagneRepository,
            OffreRepository offreRepository,
            ProfileApi profileApi,
            CampagneMapper campagneMapper,
            ApplicationEventPublisher eventPublisher,
            OffreMetrics metrics
    ) {
        this.eventPublisher = eventPublisher;
        this.metrics = metrics;
        this.campagneRepository = campagneRepository;
        this.offreRepository = offreRepository;
        this.profileApi = profileApi;
        this.campagneMapper = campagneMapper;
    }

    // =====================================
    // CREATION D'UNE CAMPAGNE
    // =====================================

    /**
     * @param advertiserId l'annonceur connecté (access token) : il doit posséder l'offre
     * @throws org.springframework.security.access.AccessDeniedException offre d'un autre annonceur (403)
     */
    @Override
    @Transactional
    public CampagneResponse createCampagne(
            Long offreId,
            Long advertiserId,
            CreateCampagneRequest request
    ) {

        log.debug(
                "Campaign creation requested offerId={}",
                offreId
        );

        Offre offre = offreRepository.findById(offreId)
                .orElseThrow(() ->
                        new OffreNotFoundException(
                                "Offre introuvable : " + offreId
                        )
                );

        OwnershipGuard.verifierProprietaire(offre, advertiserId);

        profileApi.requiredActiveAdvertiser(
                offre.getAdvertiserId()
        );

        Campagne campagne = new Campagne(
                offre,
                request.name(),
                request.startDate(),
                request.endDate(),
                request.budget(),
                request.payoutModel(),
                request.payoutValue()
        );

        Campagne savedCampagne =
                campagneRepository.save(campagne);

        CampagneResponse response =
                campagneMapper.toResponse(savedCampagne);

        Long campaignId = savedCampagne.getId();
        CampagneStatus status = savedCampagne.getStatus();

        logAfterCommit(() ->
                log.info(
                        "Campaign created campaignId={} offerId={} status={}",
                        campaignId,
                        offreId,
                        status
                )
        );

        return response;
    }

    // =====================================
    // CHANGEMENT DU STATUT D'UNE CAMPAGNE
    // =====================================

    /**
     * @param advertiserId l'annonceur connecté : il doit posséder l'offre de la campagne
     * @throws org.springframework.security.access.AccessDeniedException campagne d'un autre annonceur (403)
     */
    @Override
    @Transactional
    public void changerStatut(
            Long campagneId,
            Long advertiserId,
            CampagneStatus nouveauStatut
    ) {

        log.debug(
                "Campaign status change requested campaignId={} requestedStatus={}",
                campagneId,
                nouveauStatut
        );

        if (nouveauStatut == null) {
            throw new CampagneNotValidateException(
                    "Le statut est obligatoire"
            );
        }

        // Identifier l'offre de la campagne
        Long offreId = campagneRepository
                .findOffreIdByCampagneId(campagneId)
                .orElseThrow(() ->
                        new CampagneNotFoundException(
                                "Campagne introuvable : " + campagneId
                        )
                );

        // Verrouiller l'offre pour serialiser
        // les activations de ses campagnes
        Offre offre = offreRepository
                .findByIdForUpdate(offreId)
                .orElseThrow(() ->
                        new OffreNotFoundException(
                                "Offre introuvable : " + offreId
                        )
                );

        // Contrôle fait sur l'offre verrouillée : son propriétaire ne peut pas changer entre-temps.
        OwnershipGuard.verifierProprietaire(offre, advertiserId);

        Campagne campagne = campagneRepository
                .findById(campagneId)
                .orElseThrow(() ->
                        new CampagneNotFoundException(
                                "Campagne introuvable : " + campagneId
                        )
                );

        CampagneStatus ancienStatut = campagne.getStatus();

        // Conserver les identifiants des campagnes
        // automatiquement mises en pause
        List<Long> campagnesPausees = new ArrayList<>();

        switch (nouveauStatut) {

            case ACTIVE -> {

                profileApi.requiredActiveAdvertiser(
                        offre.getAdvertiserId()
                );

                List<Campagne> campagnesActives =
                        campagneRepository
                                .findByOffre_IdAndStatusAndIdNot(
                                        offreId,
                                        CampagneStatus.ACTIVE,
                                        campagneId
                                );

                for (Campagne autre : campagnesActives) {

                    autre.mettreEnPause();
                    campagnesPausees.add(autre.getId());
                }

                // Les anciennes campagnes doivent
                // etre PAUSED en base avant l'activation,
                // a cause de l'index unique partiel V4.
                campagneRepository.flush();

                // Les validations de statut et de date
                // restent dans l'entite Campagne.
                campagne.activer(LocalDate.now());
            }

            case PAUSED -> campagne.mettreEnPause();

            case ENDED -> campagne.terminer();

            case DRAFT -> throw new CampagneStatusConflictException(
                    "Impossible de revenir au statut DRAFT"
            );
        }

        CampagneStatus statutFinal = campagne.getStatus();
        List<Long> idsPauses = List.copyOf(campagnesPausees);

        // US8 : prévenir les autres modules. Publiés dans la transaction, les événements ne
        // partent qu'au commit ; en cas de rollback, aucun module ne réagit.
        for (Long idPause : idsPauses) {
            eventPublisher.publishEvent(new CampaignDeactivated(idPause));
        }
        if (ancienStatut != statutFinal) {
            eventPublisher.publishEvent(statutFinal == CampagneStatus.ACTIVE
                    ? new CampaignActivated(campagneId)
                    : new CampaignDeactivated(campagneId));
        }

        logAfterCommit(() -> {

            log.info(
                    "Campaign status changed campaignId={} offerId={} from={} to={}",
                    campagneId,
                    offreId,
                    ancienStatut,
                    statutFinal
            );

            for (Long idPause : idsPauses) {
                log.info(
                        "Campaign automatically paused campaignId={} offerId={} replacedByCampaignId={}",
                        idPause,
                        offreId,
                        campagneId
                );
            }
        });
    }

    // =====================================
    // LISTER LES CAMPAGNES
    // =====================================

    /**
     * @param advertiserId {@code null} : toutes les campagnes (administrateur) ;
     *                     sinon seulement celles des offres de cet annonceur
     */
    @Override
    @Transactional(readOnly = true)
    public Page<CampagneResponse> listerCampagnes(
            Long advertiserId,
            CampagneStatus status,
            Pageable pageable
    ) {

        log.debug(
                "Listing campaigns statusFilter={} page={} size={}",
                status,
                pageable.getPageNumber(),
                pageable.getPageSize()
        );

        Page<Campagne> campagnes;

        if (advertiserId != null) {

            // Filtre de propriété appliqué dans la requête SQL : la pagination
            // et le total ne comptent que les campagnes de l'annonceur.
            campagnes = status == null
                    ? campagneRepository.findByOffre_AdvertiserId(advertiserId, pageable)
                    : campagneRepository.findByOffre_AdvertiserIdAndStatus(advertiserId, status, pageable);

        } else if (status == null) {

            campagnes = campagneRepository.findAll(pageable);

        } else {

            campagnes = campagneRepository.findByStatus(
                    status,
                    pageable
            );
        }

        Page<CampagneResponse> response =
                campagnes.map(campagneMapper::toResponse);

        log.debug(
                "Campaign listing completed statusFilter={} totalElements={}",
                status,
                response.getTotalElements()
        );

        return response;
    }

    // =====================================
    // SUSPENSION AUTOMATIQUE PAR ANNONCEUR
    // =====================================

    @Override
    @Transactional
    public void mettreEnPauseCampagnesAnnonceur(
            Long advertiserId
    ) {

        log.debug(
                "Advertiser campaign suspension requested advertiserId={}",
                advertiserId
        );

        List<Campagne> campagnesActives =
                campagneRepository
                        .findByOffre_AdvertiserIdAndStatus(
                                advertiserId,
                                CampagneStatus.ACTIVE
                        );

        List<Long> idsPauses = new ArrayList<>();

        for (Campagne campagne : campagnesActives) {

            campagne.mettreEnPause();
            idsPauses.add(campagne.getId());
            eventPublisher.publishEvent(new CampaignDeactivated(campagne.getId()));   // US8
        }

        List<Long> idsConfirmes = List.copyOf(idsPauses);

        logAfterCommit(() -> {

            log.info(
                    "Advertiser campaign suspension completed advertiserId={} pausedCount={}",
                    advertiserId,
                    idsConfirmes.size()
            );
            // US5 : compté APRÈS le commit (on est dans logAfterCommit), une fois par campagne.
            metrics.campagnesMisesEnPause(CausePause.ADVERTISER_SUSPENDU, idsConfirmes.size());

            for (Long campagneId : idsConfirmes) {

                log.debug(
                        "Campaign paused following advertiser suspension campaignId={} advertiserId={}",
                        campagneId,
                        advertiserId
                );
            }
        });
    }

    // =====================================
    // BUDGET EPUISE (US8)
    // =====================================

    @Override
    @Transactional
    public void mettreEnPauseCampagneBudgetEpuise(Long campagneId) {

        Long offreId = campagneRepository
                .findOffreIdByCampagneId(campagneId)
                .orElseThrow(() ->
                        new CampagneNotFoundException(
                                "Campagne introuvable : " + campagneId
                        )
                );

        // Même verrou que changerStatut : une décision simultanée de l'advertiser
        // (activer, terminer) passe avant ou après, jamais en même temps.
        offreRepository
                .findByIdForUpdate(offreId)
                .orElseThrow(() ->
                        new OffreNotFoundException(
                                "Offre introuvable : " + offreId
                        )
                );

        Campagne campagne = campagneRepository
                .findById(campagneId)
                .orElseThrow(() ->
                        new CampagneNotFoundException(
                                "Campagne introuvable : " + campagneId
                        )
                );

        // Idempotent : déjà en pause, terminée, ou événement reçu deux fois -> rien à faire.
        if (campagne.getStatus() != CampagneStatus.ACTIVE) {
            log.info(
                    "Budget exhausted ignored campaignId={} status={}",
                    campagneId,
                    campagne.getStatus()
            );
            return;
        }

        campagne.mettreEnPause();
        eventPublisher.publishEvent(new CampaignDeactivated(campagneId));

        logAfterCommit(() -> {
            log.info(
                    "Campaign paused following budget exhaustion campaignId={} offerId={}",
                    campagneId,
                    offreId
            );
            // US5 : compté APRÈS le commit, comme le log : une pause annulée ne compte pas.
            metrics.campagnesMisesEnPause(CausePause.BUDGET_EPUISE, 1);
        });
    }

    // =====================================
    // API PUBLIQUE DU MODULE OFFRE
    // =====================================

    @Override
    @Transactional(readOnly = true)
    public CampaignInfo getCampaign(Long campaignId) {

        log.debug(
                "Public OfferApi campaign lookup requested campaignId={}",
                campaignId
        );

        Campagne campagne =
                campagneRepository.findById(campaignId)
                        .orElseThrow(() ->
                                new CampagneNotFoundException(
                                        "Campagne introuvable : " + campaignId
                                )
                        );

        CampaignInfo response =
                campagneMapper.toCampaignInfo(campagne);

        log.debug(
                "Public OfferApi campaign lookup completed campaignId={}",
                campaignId
        );

        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CampaignInfo> getAdvertiserCampaigns(Long advertiserId, Pageable pageable) {
        // Filtre de propriété dans la requête : la pagination ne compte que ses campagnes.
        return campagneRepository.findByOffre_AdvertiserId(advertiserId, pageable)
                .map(campagneMapper::toCampaignInfo);
    }

    @Override
    @Transactional(readOnly = true)
    public void requiredActiveCampaign(Long campaignId) {

        log.debug(
                "Checking active campaign campaignId={}",
                campaignId
        );

        if (campaignId == null || campaignId <= 0) {
            throw new CampagneNotFoundException(
                    "Campagne introuvable : " + campaignId
            );
        }

        Campagne campagne = campagneRepository
                .findById(campaignId)
                .orElseThrow(() ->
                        new CampagneNotFoundException(
                                "Campagne introuvable : " + campaignId
                        )
                );
        if (campagne.getStatus() != CampagneStatus.ACTIVE) {
            throw new CampagneNotActiveException(
                    "La campagne n'est pas active"
            );
        }

        log.debug(
                "Active campaign verified campaignId={}",
                campaignId
        );
    }
    // =====================================
    // LOGGING APRES COMMIT
    // =====================================

    private void logAfterCommit(Runnable action) {

        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {

                    @Override
                    public void afterCommit() {
                        action.run();
                    }
                }
        );
    }

}
