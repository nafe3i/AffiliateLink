package com.affiliatelink.affiliate.entity;

import jakarta.persistence.*;
import lombok.Getter;

import java.time.Instant;
import java.util.UUID;

@Getter
@Entity
@Table(name = "affiliate_clicks")
public class AffiliateClick {


    public static final int IP_HASH_LENGTH = 64;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "click_id", nullable = false, updatable = false)
    private UUID clickId;

    @Column(name = "participation_id", nullable = false, updatable = false)
    private Long participationId;


    @Column(name = "campaign_id", nullable = false, updatable = false)
    private Long campaignId;

    @Column(name = "ip_hash", nullable = false, updatable = false, length = IP_HASH_LENGTH)
    private String ipHash;

    @Column(name = "billable", nullable = false, updatable = false)
    private boolean billable;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;


    protected AffiliateClick() {
    }

    public AffiliateClick(Long participationId, Long campaignId, String ipHash,
                          boolean billable, Instant createdAt) {
        if (participationId == null) {
            throw new IllegalArgumentException("La participation est obligatoire");
        }
        if (campaignId == null) {
            throw new IllegalArgumentException("La campagne est obligatoire");
        }
        if (ipHash == null || ipHash.length() != IP_HASH_LENGTH) {
            throw new IllegalArgumentException(
                    "L'empreinte de l'IP doit faire " + IP_HASH_LENGTH + " caractères");
        }
        if (createdAt == null) {
            throw new IllegalArgumentException("La date du clic est obligatoire");
        }

        // Invariant : tout clic a un identifiant public imprévisible (UUID v4, SecureRandom).
        this.clickId = UUID.randomUUID();
        this.participationId = participationId;
        this.campaignId = campaignId;
        this.ipHash = ipHash;
        this.billable = billable;
        // Fournie par le service (Clock) : testable sans attendre 10 minutes.
        this.createdAt = createdAt;
    }
}