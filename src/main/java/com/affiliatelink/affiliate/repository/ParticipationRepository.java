package com.affiliatelink.affiliate.repository;

import com.affiliatelink.affiliate.entity.Participation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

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
}
