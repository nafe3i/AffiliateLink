package com.affiliatelink.affiliate.repository;

import com.affiliatelink.affiliate.entity.AffiliateClick;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import com.affiliatelink.affiliate.repository.projection.ClickCount;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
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

    // ---------------- US6 : agrégations (COUNT / SUM ... GROUP BY), calculées par PostgreSQL ----------------

    @Query("""
            select new com.affiliatelink.affiliate.repository.projection.ClickCount(c.participationId, count(c),
                   sum(case when c.billable = true then 1L else 0L end))
            from AffiliateClick c
            where c.participationId in :participationIds
            group by c.participationId
            """)
    List<ClickCount> countByParticipation(@Param("participationIds") Collection<Long> participationIds);

    @Query("""
            select new com.affiliatelink.affiliate.repository.projection.ClickCount(c.campaignId, count(c),
                   sum(case when c.billable = true then 1L else 0L end))
            from AffiliateClick c
            where c.campaignId in :campaignIds
            group by c.campaignId
            """)
    List<ClickCount> countByCampaign(@Param("campaignIds") Collection<Long> campaignIds);
}
