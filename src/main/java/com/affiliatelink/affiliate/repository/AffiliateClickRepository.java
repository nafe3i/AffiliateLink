package com.affiliatelink.affiliate.repository;

import com.affiliatelink.affiliate.entity.AffiliateClick;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;

/**
 * Accès aux clics (table affiliate_clicks, migration V10).
 */
public interface AffiliateClickRepository extends JpaRepository<AffiliateClick, Long> {

    /**
     * Règle des 10 minutes : existe-t-il déjà un clic FACTURABLE pour ce lien et cette IP
     * depuis {@code since} ?
     *
     * <p>Méthode dérivée : Spring Data lit le nom morceau par morceau :
     * <pre>
     * existsBy             -> SELECT 1 ... LIMIT 1 (renvoie un boolean)
     * ParticipationId      -> WHERE participation_id = ?1
     * And IpHash           -> AND ip_hash = ?2
     * And BillableTrue     -> AND billable = true      (aucun paramètre : la valeur est dans le nom)
     * And CreatedAtAfter   -> AND created_at &gt; ?3
     * </pre>
     * L'index (participation_id, ip_hash, created_at) de V10 rend cette requête rapide.</p>
     *
     * <p><b>Pourquoi « BillableTrue » ?</b> On compare au dernier clic FACTURABLE, pas au dernier
     * clic tout court. Sinon, un visiteur qui clique toutes les 5 minutes repousserait sans fin
     * la fenêtre et ne serait plus jamais facturable (scénario 2.2 : à 15 min, c'est facturable).</p>
     */
    boolean existsByParticipationIdAndIpHashAndBillableTrueAndCreatedAtAfter(
            Long participationId, String ipHash, Instant since);
}
