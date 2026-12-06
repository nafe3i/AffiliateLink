package com.affiliatelink.security.repository;

import com.affiliatelink.security.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    // Recherche par empreinte : on hache le token reçu, puis on cherche ce hash.
    Optional<RefreshToken> findByTokenHash(String tokenHash);
}
