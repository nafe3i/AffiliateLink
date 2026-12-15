package com.affiliatelink.affiliate.repository;

import com.affiliatelink.affiliate.entity.CampaignBudget;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Optional;

public interface CampaignBudgetRepository extends JpaRepository<CampaignBudget, Long> {

    // Crée la ligne à la première commission de la campagne.
    // ON CONFLICT DO NOTHING : si deux transactions la créent en même temps, la seconde attend
    // la première puis ne fait rien (au lieu d'échouer sur la clé primaire).
    @Modifying
    @Query(value = """
            INSERT INTO affiliate_campaign_budgets (campaign_id, total_amount, consumed_amount)
            VALUES (:campaignId, :totalAmount, 0)
            ON CONFLICT (campaign_id) DO NOTHING
            """, nativeQuery = true)
    int createIfAbsent(@Param("campaignId") Long campaignId, @Param("totalAmount") BigDecimal totalAmount);

    // SELECT ... FOR UPDATE : la ligne reste verrouillée jusqu'à la fin de la transaction.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<CampaignBudget> findWithLockByCampaignId(Long campaignId);
}
