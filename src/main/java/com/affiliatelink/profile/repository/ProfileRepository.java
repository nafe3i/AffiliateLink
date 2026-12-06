package com.affiliatelink.profile.repository;

import com.affiliatelink.profile.entity.Profile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ProfileRepository extends JpaRepository<Profile, Long> {

    boolean existsByEmail(String email);

    // Requête dérivée : SELECT ... WHERE email = ? (unique en base)
    Optional<Profile> findByEmail(String email);
}
