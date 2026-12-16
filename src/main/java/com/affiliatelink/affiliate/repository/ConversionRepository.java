package com.affiliatelink.affiliate.repository;

import com.affiliatelink.affiliate.entity.Conversion;
import com.affiliatelink.affiliate.repository.projection.ConversionCount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

import java.util.Optional;

public interface ConversionRepository extends JpaRepository<Conversion, Long> {

    Optional<Conversion> findByAdvertiserIdAndOrderNumber(Long advertiserId, String orderNumber);

    // US6 : conversions par participation (via le clic qui les a amenées).
    @Query("""
            select new com.affiliatelink.affiliate.repository.projection.ConversionCount(cl.participationId, count(cv))
            from Conversion cv, AffiliateClick cl
            where cv.affiliateClickId = cl.id
              and cl.participationId in :participationIds
            group by cl.participationId
            """)
    List<ConversionCount> countByParticipation(@Param("participationIds") Collection<Long> participationIds);

    @Query("""
            select new com.affiliatelink.affiliate.repository.projection.ConversionCount(cv.campaignId, count(cv))
            from Conversion cv
            where cv.campaignId in :campaignIds
            group by cv.campaignId
            """)
    List<ConversionCount> countByCampaign(@Param("campaignIds") Collection<Long> campaignIds);
}
