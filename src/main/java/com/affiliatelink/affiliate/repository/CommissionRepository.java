package com.affiliatelink.affiliate.repository;

import com.affiliatelink.affiliate.entity.Commission;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;

public interface CommissionRepository extends JpaRepository<Commission, Long> {

    Optional<Commission> findByConversionId(Long conversionId);

    // US5 : une validation et un refus simultanés de la même commission passent l'un après
    // l'autre ; le second voit le statut final et répond 409.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Commission> findWithLockById(Long id);
}
