package com.affiliatelink.offre.service;

import com.affiliatelink.offre.dto.CampagneResponse;
import com.affiliatelink.offre.dto.CreateCampagneRequest;
import com.affiliatelink.offre.entity.enums.CampagneStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Cas d'utilisation des campagnes, côté module offre (contrôleurs, listeners).
 *
 * <p>Interne au module : les autres modules passent par {@link com.affiliatelink.offre.OfferApi}.
 * Implémentation : {@link com.affiliatelink.offre.service.impl.CampagneServiceImpl}.</p>
 */
public interface CampagneService {

    /**
     * Crée une campagne (statut DRAFT) sur une offre de l'advertiser.
     *
     * @throws com.affiliatelink.common.exception.offre.OffreNotFoundException offre inconnue
     */
    CampagneResponse createCampagne(Long offreId, Long advertiserId, CreateCampagneRequest request);

    /**
     * Change le statut d'une campagne de l'advertiser (activer, mettre en pause, terminer).
     *
     * @throws com.affiliatelink.common.exception.offre.CampagneNotFoundException campagne inconnue
     * @throws com.affiliatelink.common.exception.offre.CampagneStatusConflictException transition impossible
     */
    void changerStatut(Long campagneId, Long advertiserId, CampagneStatus nouveauStatut);

    /**
     * Liste paginée des campagnes, filtrée par advertiser (null = toutes, pour l'admin) et par statut.
     */
    Page<CampagneResponse> listerCampagnes(Long advertiserId, CampagneStatus status, Pageable pageable);

    /** Met en pause les campagnes actives d'un advertiser suspendu (événement ProfileSuspended). */
    void mettreEnPauseCampagnesAnnonceur(Long advertiserId);
}
