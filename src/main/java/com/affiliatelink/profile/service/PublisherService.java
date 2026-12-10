package com.affiliatelink.profile.service;

import com.affiliatelink.profile.dto.publisherDto.CreatePublisherRequestDTO;
import com.affiliatelink.profile.dto.publisherDto.PublisherResponseDTO;

import java.util.List;

/**
 * Cas d'utilisation des publishers.
 *
 * <p>Implémentation : {@link com.affiliatelink.profile.service.impl.PublisherServiceImpl}.</p>
 */
public interface PublisherService {

    /**
     * Inscrit un publisher (statut PENDING, mot de passe haché).
     *
     * @throws com.affiliatelink.common.exception.profil.EmailAlreadyExistsException e-mail déjà utilisé
     */
    PublisherResponseDTO createpublisher(CreatePublisherRequestDTO dtoRequest);

    List<PublisherResponseDTO> getAllPublisher();

    /** @throws com.affiliatelink.common.exception.profil.ProfileNotFoundException publisher inconnu */
    PublisherResponseDTO getPublisher(Long idPublisher);
}
