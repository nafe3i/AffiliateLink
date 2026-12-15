package com.affiliatelink.affiliate.entity;

import com.affiliatelink.affiliate.entity.enums.CommissionStatus;
import jakarta.persistence.*;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Ce que gagne un publisher pour un résultat (US4).
 *
 * <p>Origine : un clic facturable (CPC) OU une conversion (CPL, CPA), jamais les deux.
 * Les deux fabriques {@link #forClick} et {@link #forConversion} rendent l'erreur impossible ;
 * le CHECK de V13 la refuse aussi en base.</p>
 */
@Getter
@Entity
@Table(name = "affiliate_commissions")
public class Commission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "publisher_id", nullable = false, updatable = false)
    private Long publisherId;

    // Copié ici : US5 vérifie la propriété sans appeler le module offre.
    @Column(name = "advertiser_id", nullable = false, updatable = false)
    private Long advertiserId;

    @Column(name = "campaign_id", nullable = false, updatable = false)
    private Long campaignId;

    @Column(name = "affiliate_click_id", updatable = false)
    private Long affiliateClickId;

    @Column(name = "conversion_id", updatable = false)
    private Long conversionId;

    @Column(name = "amount", nullable = false, updatable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private CommissionStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Commission() {
    }

    private Commission(Long publisherId, Long advertiserId, Long campaignId,
                       Long affiliateClickId, Long conversionId,
                       BigDecimal amount, Instant createdAt) {
        if (publisherId == null || advertiserId == null || campaignId == null) {
            throw new IllegalArgumentException("Publisher, advertiser et campagne sont obligatoires");
        }
        if ((affiliateClickId == null) == (conversionId == null)) {
            throw new IllegalArgumentException("Une commission a exactement une origine : un clic ou une conversion");
        }
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Le montant de la commission doit être positif");
        }
        if (createdAt == null) {
            throw new IllegalArgumentException("La date de création est obligatoire");
        }

        this.publisherId = publisherId;
        this.advertiserId = advertiserId;
        this.campaignId = campaignId;
        this.affiliateClickId = affiliateClickId;
        this.conversionId = conversionId;
        this.amount = amount;
        // Invariant : une commission naît toujours en attente de validation.
        this.status = CommissionStatus.PENDING;
        this.createdAt = createdAt;
    }

    /** CPC : un clic facturable. */
    public static Commission forClick(AffiliateClick click, Long publisherId, Long advertiserId,
                                      BigDecimal amount, Instant createdAt) {
        return new Commission(publisherId, advertiserId, click.getCampaignId(),
                click.getId(), null, amount, createdAt);
    }

    /** CPL / CPA : une inscription ou une vente déclarée par la marque. */
    public static Commission forConversion(Conversion conversion, Long publisherId,
                                           BigDecimal amount, Instant createdAt) {
        return new Commission(publisherId, conversion.getAdvertiserId(), conversion.getCampaignId(),
                null, conversion.getId(), amount, createdAt);
    }
}
