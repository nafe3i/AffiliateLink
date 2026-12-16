package com.affiliatelink.affiliate.repository;

import com.affiliatelink.affiliate.entity.Participation;
import com.affiliatelink.affiliate.entity.enums.ParticipationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ParticipationRepository extends JpaRepository<Participation, Long> {

    boolean existsByPublisherIdAndCampaignId(Long publisherId, Long campaignId);

    boolean existsByAffiliateCode(String affiliateCode);

    /**
     * US2 : retrouve la participation à partir du code présent dans le lien (/r/{code}).
     *
     * <p>{@link Optional} plutôt que {@code null} : le type dit clairement « peut être absent »,
     * et l'appelant est obligé de traiter ce cas (orElseThrow -> 404).
     * La contrainte UNIQUE(affiliate_code) de V9 garantit au plus une ligne.</p>
     */
    Optional<Participation> findByAffiliateCode(String affiliateCode);

    // US6 : participations d'un publisher, paginées.
    Page<Participation> findByPublisherId(Long publisherId, Pageable pageable);

    // US8 : bascule en une requête toutes les participations d'une campagne (from -> to).
    // Le filtre sur l'ancien statut rend l'opération idempotente.
    @Modifying(clearAutomatically = true)
    @Query("""
            update Participation p set p.statusParticipation = :to
            where p.campaignId = :campaignId and p.statusParticipation = :from
            """)
    int updateStatusByCampaign(@Param("campaignId") Long campaignId,
                               @Param("from") ParticipationStatus from,
                               @Param("to") ParticipationStatus to);
}
