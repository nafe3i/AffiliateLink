package com.affiliatelink.profile.service;

import com.affiliatelink.profile.ProfileAuthenticationApi;
import com.affiliatelink.profile.ProfileCredentials;
import com.affiliatelink.profile.entity.Profile;
import com.affiliatelink.profile.entity.enums.ProfileStatus;
import com.affiliatelink.profile.repository.ProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Implémentation interne de {@link ProfileAuthenticationApi}.
 * Aucun log ici : l'e-mail est une donnée personnelle (loi 09-08).
 */
@Service
public class ProfileAuthenticationService implements ProfileAuthenticationApi {

    private final ProfileRepository profileRepository;

    public ProfileAuthenticationService(ProfileRepository profileRepository) {
        this.profileRepository = profileRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ProfileCredentials> findCredentialsByEmail(String email) {
        if (email == null || email.isBlank()) {
            return Optional.empty();
        }
        return profileRepository.findByEmail(email).map(this::toCredentials);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ProfileCredentials> findCredentialsById(Long profileId) {
        if (profileId == null) {
            return Optional.empty();
        }
        return profileRepository.findById(profileId).map(this::toCredentials);
    }

    private ProfileCredentials toCredentials(Profile profile) {
        return new ProfileCredentials(
                profile.getId(),
                profile.getEmail(),
                profile.getPasswordHash(),
                profile.getRole(),
                profile.getStatus() == ProfileStatus.ACTIVE
        );
    }
}
