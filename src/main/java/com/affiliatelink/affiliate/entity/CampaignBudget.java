package com.affiliatelink.affiliate.entity;

import jakarta.persistence.*;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Compteur de budget d'une campagne (US4) : combien a déjà été promis aux publishers.
 *
 * <p>La ligne est créée par {@code CampaignBudgetRepository.createIfAbsent}, puis lue sous
 * verrou pessimiste : deux commissions simultanées de la même campagne passent l'une après
 * l'autre, et la seconde voit le montant consommé par la première.</p>
 */
@Getter
@Entity
@Table(name = "affiliate_campaign_budgets")
public class CampaignBudget {

    // Clé = id de la campagne : une seule ligne par campagne.
    @Id
    @Column(name = "campaign_id", nullable = false, updatable = false)
    private Long campaignId;

    @Column(name = "total_amount", nullable = false, updatable = false, precision = 14, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "consumed_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal consumedAmount;

    @Column(name = "exhausted_at")
    private Instant exhaustedAt;

    protected CampaignBudget() {
    }

    public BigDecimal remaining() {
        return totalAmount.subtract(consumedAmount);
    }

    public boolean canAfford(BigDecimal amount) {
        return remaining().compareTo(amount) >= 0;
    }

    /**
     * Prélève un montant. Invariant : consumed ≤ total (aussi garanti par le CHECK de V12).
     */
    public void consume(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Le montant prélevé doit être positif");
        }
        if (!canAfford(amount)) {
            throw new IllegalStateException("Budget insuffisant pour la campagne " + campaignId);
        }
        consumedAmount = consumedAmount.add(amount);
    }

    /**
     * Marque le budget épuisé s'il ne couvre plus la plus petite commission possible.
     *
     * @return true la première fois seulement : l'événement n'est publié qu'une fois
     */
    public boolean markExhaustedIfNeeded(BigDecimal smallestCommission, Instant now) {
        if (exhaustedAt != null || canAfford(smallestCommission)) {
            return false;
        }
        exhaustedAt = now;
        return true;
    }

    /**
     * Rend un montant au budget : une commission refusée ne sera pas payée (US5).
     *
     * <p>Si le budget avait été déclaré épuisé et couvre de nouveau la plus petite commission,
     * il redevient disponible : un prochain épuisement publiera de nouveau l'événement.</p>
     */
    public void release(BigDecimal amount, BigDecimal smallestCommission) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Le montant rendu doit être positif");
        }
        if (amount.compareTo(consumedAmount) > 0) {
            throw new IllegalStateException("Impossible de rendre plus que le montant consommé");
        }
        consumedAmount = consumedAmount.subtract(amount);
        if (exhaustedAt != null && canAfford(smallestCommission)) {
            exhaustedAt = null;
        }
    }
}
