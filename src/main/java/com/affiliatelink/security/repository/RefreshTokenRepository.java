package com.affiliatelink.security.repository;

import com.affiliatelink.security.entity.RefreshToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    // Recherche par empreinte : on hache le token reçu, puis on cherche ce hash.
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    /**
     * Même recherche, avec un verrou en écriture (SELECT ... FOR UPDATE) jusqu'à la fin de la
     * transaction : si deux requêtes présentent le même token en même temps, la seconde attend
     * que la première l'ait révoqué, puis le voit révoqué. Un token ne sert donc qu'une fois.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM RefreshToken t WHERE t.tokenHash = :tokenHash")
    Optional<RefreshToken> findForUpdateByTokenHash(@Param("tokenHash") String tokenHash);

    /** Révoque en une requête tous les tokens encore valides d'une famille (une session). */
    @Modifying
    @Query("UPDATE RefreshToken t SET t.revokedAt = :now WHERE t.familyId = :familyId AND t.revokedAt IS NULL")
    int revokeFamily(@Param("familyId") UUID familyId, @Param("now") Instant now);
}
