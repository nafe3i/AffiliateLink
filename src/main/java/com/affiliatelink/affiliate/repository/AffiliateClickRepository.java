package com.affiliatelink.affiliate.repository;

import com.affiliatelink.affiliate.entity.AffiliateClick;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Accès aux clics (table affiliate_clicks, migration V10).
 */
public interface AffiliateClickRepository extends JpaRepository<AffiliateClick, Long> {

    boolean existsByParticipationIdAndIpHashAndBillableTrueAndCreatedAtAfter(Long participationId, String ipHash, Instant since);

    // SELECT ... FOR UPDATE : la ligne du clic reste verrouillée jusqu'à la fin de la transaction (US3).
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<AffiliateClick> findWithLockByClickId(UUID clickId);
}
