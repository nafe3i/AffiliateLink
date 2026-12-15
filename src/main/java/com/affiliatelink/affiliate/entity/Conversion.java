package com.affiliatelink.affiliate.entity;

import com.affiliatelink.affiliate.entity.enums.ConversionType;
import jakarta.persistence.*;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Entity
@Table(name = "affiliate_conversions")
public class Conversion {

    public static final int ORDER_NUMBER_MAX_LENGTH = 100;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Clé technique du clic (affiliate_clicks.id), pas l'UUID public envoyé par la marque.
    @Column(name = "affiliate_click_id", nullable = false, updatable = false)
    private Long affiliateClickId;

    @Column(name = "campaign_id", nullable = false, updatable = false)
    private Long campaignId;

    @Column(name = "advertiser_id", nullable = false, updatable = false)
    private Long advertiserId;

    @Column(name = "order_number", nullable = false, updatable = false, length = ORDER_NUMBER_MAX_LENGTH)
    private String orderNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, updatable = false, length = 20)
    private ConversionType type;

    // Facultatif : une inscription (LEAD) n'a pas de montant.
    @Column(name = "sale_amount", updatable = false, precision = 14, scale = 2)
    private BigDecimal saleAmount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Conversion() {
    }

    public Conversion(Long affiliateClickId, Long campaignId, Long advertiserId, String orderNumber,
                      ConversionType type, BigDecimal saleAmount, Instant createdAt) {
        if (affiliateClickId == null) {
            throw new IllegalArgumentException("Le clic est obligatoire");
        }
        if (campaignId == null) {
            throw new IllegalArgumentException("La campagne est obligatoire");
        }
        if (advertiserId == null) {
            throw new IllegalArgumentException("L'annonceur est obligatoire");
        }
        if (orderNumber == null || orderNumber.isBlank()) {
            throw new IllegalArgumentException("Le numéro de commande est obligatoire");
        }
        if (orderNumber.length() > ORDER_NUMBER_MAX_LENGTH) {
            throw new IllegalArgumentException(
                    "Le numéro de commande ne peut pas dépasser " + ORDER_NUMBER_MAX_LENGTH + " caractères");
        }
        if (type == null) {
            throw new IllegalArgumentException("Le type de conversion est obligatoire");
        }
        if (saleAmount != null && saleAmount.signum() <= 0) {
            throw new IllegalArgumentException("Le montant de la vente doit être positif");
        }
        if (createdAt == null) {
            throw new IllegalArgumentException("La date de la conversion est obligatoire");
        }

        this.affiliateClickId = affiliateClickId;
        this.campaignId = campaignId;
        this.advertiserId = advertiserId;
        this.orderNumber = orderNumber;
        this.type = type;
        this.saleAmount = saleAmount;
        this.createdAt = createdAt;
    }
}
