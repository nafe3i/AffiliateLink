package com.affiliatelink.affiliate.entity;

import com.affiliatelink.affiliate.entity.enums.ParticipationStatus;
import jakarta.persistence.*;
import lombok.Getter;

import java.time.Instant;

/**
 * Participation d'un publisher à une campagne (US1).
 *
 * <p>Le publisher et la campagne appartiennent à d'autres modules (profile, offre) :
 * on ne garde que leurs identifiants (référence par identité), jamais leurs entités.</p>
 *
 * <p>Invariants garantis par le constructeur : identifiants et code présents,
 * statut initial ACTIVE. Les règles qui demandent d'autres données (publisher actif,
 * campagne active, pas de doublon) sont vérifiées par le service.</p>
 */
@Getter
@Entity
@Table(name = "affiliate_participations")
public class Participation {

    /** Longueur du code d'affiliation : identique au VARCHAR de la migration V9. */
    public static final int AFFILIATE_CODE_LENGTH = 16;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "publisher_id", nullable = false, updatable = false)
    private Long publisherId;

    @Column(name = "campaign_id", nullable = false, updatable = false)
    private Long campaignId;

    @Column(name = "affiliate_code", nullable = false, updatable = false,
            length = AFFILIATE_CODE_LENGTH)
    private String affiliateCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "status_participation", nullable = false, length = 20)
    private ParticipationStatus statusParticipation;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** Réservé à JPA, qui recrée l'objet à partir d'une ligne de la table. */
    protected Participation() {
    }

    public Participation(Long publisherId, Long campaignId, String affiliateCode) {
        if (publisherId == null) {
            throw new IllegalArgumentException("Le publisher est obligatoire");
        }
        if (campaignId == null) {
            throw new IllegalArgumentException("La campagne est obligatoire");
        }
        if (affiliateCode == null || affiliateCode.isBlank()) {
            throw new IllegalArgumentException("Le code d'affiliation est obligatoire");
        }
        if (affiliateCode.length() > AFFILIATE_CODE_LENGTH) {
            throw new IllegalArgumentException(
                    "Le code d'affiliation dépasse " + AFFILIATE_CODE_LENGTH + " caractères");
        }

        this.publisherId = publisherId;
        this.campaignId = campaignId;
        this.affiliateCode = affiliateCode;
        // Invariant : une participation neuve est toujours active.
        this.statusParticipation = ParticipationStatus.ACTIVE;
        // Posée ici (et non par Hibernate à l'INSERT) : la date existe dès la création,
        // y compris dans un test unitaire sans base de données.
        this.createdAt = Instant.now();
    }
}
