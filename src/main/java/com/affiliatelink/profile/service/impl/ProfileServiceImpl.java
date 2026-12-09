
package com.affiliatelink.profile.service.impl;

import com.affiliatelink.common.exception.profil.AdvertiserNotActiveException;
import com.affiliatelink.common.exception.profil.PublisherNotActiveException;
import com.affiliatelink.profile.ProfileApi;
import com.affiliatelink.profile.entity.Advertiser;
import com.affiliatelink.profile.entity.Publisher;
import com.affiliatelink.profile.repository.AdvertiserRepository;
import com.affiliatelink.profile.repository.PublisherRepository;
import com.affiliatelink.profile.service.ProfileService;
import com.affiliatelink.common.exception.profil.ProfileNotFoundException;
import com.affiliatelink.profile.ProfileRole;
import com.affiliatelink.profile.ProfileSuspended;
import com.affiliatelink.profile.dto.ProfileDTO;
import com.affiliatelink.profile.entity.Profile;
import com.affiliatelink.profile.entity.enums.ProfileStatus;
import com.affiliatelink.profile.repository.ProfileRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class ProfileServiceImpl implements ProfileService, ProfileApi {

    private static final Logger log =
            LoggerFactory.getLogger(ProfileServiceImpl.class);

    private final ProfileRepository profileRepository;
    private final AdvertiserRepository advertiserRepository;
    private final ApplicationEventPublisher applicationEventPublisher;
    private final PublisherRepository publisherRepository;

    public ProfileServiceImpl(
            ProfileRepository profileRepository, AdvertiserRepository advertiserRepository,
            ApplicationEventPublisher applicationEventPublisher, PublisherRepository publisherRepository
    ) {
        this.profileRepository = profileRepository;
        this.advertiserRepository = advertiserRepository;
        this.applicationEventPublisher = applicationEventPublisher;
        this.publisherRepository = publisherRepository;
    }

    // =====================================
    // CHANGEMENT DE STATUT D'UN PROFIL
    // =====================================
    // Deux operations explicites plutot qu'une bascule : le client exprime son
    // intention, et rejouer la meme requete ne remet pas le compte dans l'etat
    // precedent. Une transition impossible (ex. suspendre un compte deja suspendu)
    // leve ProfileStatusConflictException depuis l'entite.

    @Override
    @Transactional
    public ProfileDTO activateProfile(Long idProfile) {

        log.debug("Profile activation requested profileId={}", idProfile);

        Profile profile = findProfile(idProfile);
        ProfileStatus ancienStatut = profile.getStatus();

        // PENDING ou SUSPENDED -> ACTIVE
        profile.activate();

        logStatusChangeAfterCommit(
                profile.getId(),
                ancienStatut,
                profile.getStatus(),
                profile.getRole(),
                false
        );

        return toDto(profile);
    }

    @Override
    @Transactional
    public ProfileDTO suspendProfile(Long idProfile) {

        log.debug("Profile suspension requested profileId={}", idProfile);

        Profile profile = findProfile(idProfile);
        ProfileStatus ancienStatut = profile.getStatus();
        ProfileRole role = profile.getRole();

        // ACTIVE -> SUSPENDED
        profile.suspend();

        // Les campagnes appartiennent aux advertisers.
        // Ne pas publier cet evenement pour un publisher ou un admin.
        boolean suspensionEventPublished = false;
        if (role == ProfileRole.ADVERTISER) {

            applicationEventPublisher.publishEvent(
                    new ProfileSuspended(profile.getId())
            );

            suspensionEventPublished = true;

            log.debug(
                    "ProfileSuspended event published profileId={}",
                    idProfile
            );
        }

        logStatusChangeAfterCommit(
                profile.getId(),
                ancienStatut,
                profile.getStatus(),
                role,
                suspensionEventPublished
        );

        return toDto(profile);
    }

    private Profile findProfile(Long idProfile) {
        return profileRepository.findById(idProfile)
                .orElseThrow(() ->
                        new ProfileNotFoundException(
                                "Profile not found : " + idProfile
                        )
                );
    }

    private static ProfileDTO toDto(Profile profile) {
        return new ProfileDTO(
                profile.getId(),
                profile.getEmail(),
                profile.getStatus()
        );
    }

    // =====================================
    // LOGGING APRES COMMIT
    // =====================================

    private void logStatusChangeAfterCommit(
            Long profileId,
            ProfileStatus ancienStatut,
            ProfileStatus nouveauStatut,
            ProfileRole role,
            boolean suspensionEventPublished
    ) {

        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {

                    @Override
                    public void afterCommit() {

                        log.info(
                                "Profile status changed profileId={} type={} from={} to={}",
                                profileId,
                                role,
                                ancienStatut,
                                nouveauStatut
                        );

                        if (suspensionEventPublished) {

                            log.info(
                                    "Advertiser suspension event published profileId={}",
                                    profileId
                            );
                        }
                    }
                }
        );
    }

    @Override
    @Transactional(readOnly = true)
    public void requiredActiveAdvertiser(Long advertiserId) {

        log.debug(
                "Checking active advertiser advertiserId={}",
                advertiserId
        );

        if (advertiserId == null || advertiserId <= 0) {
            throw new ProfileNotFoundException(
                    "Advertiser not found : " + advertiserId
            );
        }

        Advertiser advertiser = advertiserRepository
                .findById(advertiserId)
                .orElseThrow(() ->
                        new ProfileNotFoundException(
                                "Advertiser not found : " + advertiserId
                        )
                );

        if (advertiser.getStatus() != ProfileStatus.ACTIVE) {
            throw new AdvertiserNotActiveException(
                    "Advertiser not active"
            );
        }

        log.debug(
                "Active advertiser verified advertiserId={}",
                advertiserId
        );
    }

    @Override
    @Transactional(readOnly = true)
    public void requiredActivePublisher(Long publisherId) {

        log.debug(
                "Checking active publisher publisherId={}",
                publisherId
        );

        if (publisherId == null || publisherId <= 0) {
            throw new ProfileNotFoundException(
                    "Publisher not found : " + publisherId
            );
        }

        Publisher publisher = publisherRepository
                .findById(publisherId)
                .orElseThrow(() ->
                        new ProfileNotFoundException(
                                "Publisher not found : " + publisherId
                        )
                );

        if (publisher.getStatus() != ProfileStatus.ACTIVE) {
            throw new PublisherNotActiveException(
                    "Publisher not active"
            );
        }

        log.debug(
                "Active publisher verified publisherId={}",
                publisherId
        );
    }

}
