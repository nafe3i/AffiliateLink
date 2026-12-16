package com.affiliatelink.affiliate.repository;

import com.affiliatelink.affiliate.entity.Commission;
import com.affiliatelink.affiliate.entity.enums.CommissionStatus;
import com.affiliatelink.affiliate.repository.projection.CommissionTotal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

import java.util.Optional;

public interface CommissionRepository extends JpaRepository<Commission, Long> {

    Optional<Commission> findByConversionId(Long conversionId);

    // US5 : une validation et un refus simultanés de la même commission passent l'un après
    // l'autre ; le second voit le statut final et répond 409.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Commission> findWithLockById(Long id);

    // ---------------- US6 : tableaux de bord ----------------

    // Gains d'UN publisher par campagne et par statut.
    @Query("""
            select new com.affiliatelink.affiliate.repository.projection.CommissionTotal(cm.campaignId, cm.status, sum(cm.amount))
            from Commission cm
            where cm.publisherId = :publisherId and cm.campaignId in :campaignIds
            group by cm.campaignId, cm.status
            """)
    List<CommissionTotal> sumForPublisher(@Param("publisherId") Long publisherId,
                                          @Param("campaignIds") Collection<Long> campaignIds);

    // Commissions de TOUTES les participations d'une campagne, par statut.
    @Query("""
            select new com.affiliatelink.affiliate.repository.projection.CommissionTotal(cm.campaignId, cm.status, sum(cm.amount))
            from Commission cm
            where cm.campaignId in :campaignIds
            group by cm.campaignId, cm.status
            """)
    List<CommissionTotal> sumByCampaign(@Param("campaignIds") Collection<Long> campaignIds);

    // Listes paginées : chacun ne voit que ses commissions (filtre dans la requête).
    Page<Commission> findByPublisherId(Long publisherId, Pageable pageable);

    Page<Commission> findByPublisherIdAndStatus(Long publisherId, CommissionStatus status, Pageable pageable);

    Page<Commission> findByAdvertiserId(Long advertiserId, Pageable pageable);

    Page<Commission> findByAdvertiserIdAndStatus(Long advertiserId, CommissionStatus status, Pageable pageable);
}
