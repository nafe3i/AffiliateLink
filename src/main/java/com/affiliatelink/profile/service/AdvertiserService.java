package com.affiliatelink.profile.service;

import com.affiliatelink.profile.dto.advertiserDto.AdvetiserResponseDTO;
import com.affiliatelink.profile.dto.advertiserDto.CreateAdvertiserRequestDto;

import java.util.List;

/**
 * Cas d'utilisation des advertisers, côté module profile.
 *
 * <p>Les autres modules passent par {@link com.affiliatelink.profile.ProfileApi}.
 * Implémentation : {@link com.affiliatelink.profile.service.impl.AdvertiserServiceImpl}.</p>
 */
public interface AdvertiserService {

    /**
     * Inscrit un advertiser (statut PENDING, mot de passe haché).
     *
     * @throws com.affiliatelink.common.exception.profil.EmailAlreadyExistsException e-mail déjà utilisé
     */
    AdvetiserResponseDTO createAdvertiser(CreateAdvertiserRequestDto request);

    List<AdvetiserResponseDTO> getAllAdvertisers();

    /** @throws com.affiliatelink.common.exception.profil.ProfileNotFoundException advertiser inconnu */
    AdvetiserResponseDTO getAdvertiser(Long idAdvertiser);
}
