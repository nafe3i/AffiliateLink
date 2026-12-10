package com.affiliatelink.profile.service;

import com.affiliatelink.profile.dto.ProfileDTO;

/**
 * Modération des comptes par l'administrateur.
 *
 * <p>Implémentation : {@link com.affiliatelink.profile.service.impl.ProfileServiceImpl}.</p>
 */
public interface ProfileService {

    /**
     * Active un compte PENDING ou SUSPENDED.
     *
     * @throws com.affiliatelink.common.exception.profil.ProfileNotFoundException profil inconnu
     * @throws com.affiliatelink.common.exception.profil.ProfileStatusConflictException transition impossible
     */
    ProfileDTO activateProfile(Long idProfile);

    /**
     * Suspend un compte ACTIVE et publie l'événement ProfileSuspended.
     *
     * @throws com.affiliatelink.common.exception.profil.ProfileNotFoundException profil inconnu
     * @throws com.affiliatelink.common.exception.profil.ProfileStatusConflictException transition impossible
     */
    ProfileDTO suspendProfile(Long idProfile);
}
