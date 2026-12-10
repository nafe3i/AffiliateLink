package com.affiliatelink.offre.service;

import com.affiliatelink.common.domain.Niche;
import com.affiliatelink.offre.dto.CreateOffreRequest;
import com.affiliatelink.offre.dto.OffreDetailResponse;
import com.affiliatelink.offre.dto.OffreResponse;
import com.affiliatelink.offre.dto.UpdateOffreRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Cas d'utilisation des offres.
 *
 * <p>Implémentation : {@link com.affiliatelink.offre.service.impl.OffreServiceImpl}.</p>
 */
public interface OffreService {

    /**
     * Crée une offre pour un advertiser actif.
     *
     * @throws com.affiliatelink.common.exception.profil.AdvertiserNotActiveException advertiser non actif
     */
    OffreResponse creerOffre(Long advertiserId, CreateOffreRequest request);

    /** Catalogue paginé, filtrable par niche, advertiser, tag et mot-clé (filtres optionnels). */
    Page<OffreResponse> getAllOffres(
            Niche niche,
            Long advertiserId,
            String tagName,
            String keyword,
            Pageable pageable
    );

    /** @throws com.affiliatelink.common.exception.offre.OffreNotFoundException offre inconnue */
    OffreResponse getOffre(Long offreId);

    /**
     * Modifie une offre ; seul son advertiser propriétaire en a le droit.
     *
     * @throws com.affiliatelink.common.exception.offre.OffreNotFoundException offre inconnue
     */
    OffreResponse modifierOffre(Long id, Long advertiserId, UpdateOffreRequest request);

    /** Offre avec ses campagnes. */
    OffreDetailResponse consulterOffreAvecCampagnes(Long id);
}
