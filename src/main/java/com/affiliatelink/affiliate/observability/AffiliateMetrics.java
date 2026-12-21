package com.affiliatelink.affiliate.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Métriques métier du module affiliate (brief 3, US5) : façade au-dessus de Micrometer.
 *
 * <p>Les services disent CE QUI S'EST PASSÉ, en mots du métier ({@code commissionCreee(CPA)}) ;
 * cette classe seule sait COMMENT l'enregistrer : noms des métriques, tags, valeurs.
 * Une seule source de vérité : une faute de frappe dans un nom ne peut pas créer une métrique fantôme.</p>
 *
 * <p>Les tags ne prennent que des valeurs d'enums : liste fermée, cardinalité bornée.
 * Jamais d'identifiant (clickId, advertiserId...) : ils restent dans les logs et les traces.</p>
 *
 * <p>Tous les compteurs sont créés AU DÉMARRAGE, à zéro : Grafana affiche 0
 * au lieu de "No data" pour un événement qui n'est encore jamais arrivé.</p>
 */
@Component
public class AffiliateMetrics {

    static final String CLICS = "affiliate.clics";
    static final String POSTBACKS = "affiliate.postbacks";
    static final String POSTBACKS_LIMITES = "affiliate.postbacks.limites";
    static final String COMMISSIONS = "affiliate.commissions";
    static final String COMMISSIONS_DECISIONS = "affiliate.commissions.decisions";

    private final MeterRegistry registry;

    private final Counter clicsFacturables;
    private final Counter clicsNonFacturables;
    private final Counter postbacksLimites;
    private final Map<ModeleCommission, Counter> commissions = new EnumMap<>(ModeleCommission.class);
    private final Map<DecisionCommission, Counter> decisions = new EnumMap<>(DecisionCommission.class);
    // ConcurrentHashMap : plusieurs postbacks simultanés peuvent y accéder (threads Tomcat).
    private final Map<String, Timer> postbacks = new ConcurrentHashMap<>();

    public AffiliateMetrics(MeterRegistry registry) {
        this.registry = registry;

        clicsFacturables = clicCounter(true);
        clicsNonFacturables = clicCounter(false);

        postbacksLimites = Counter.builder(POSTBACKS_LIMITES)
                .description("Postbacks refusés par la limite de débit (429)")
                .register(registry);

        for (ModeleCommission modele : ModeleCommission.values()) {
            commissions.put(modele, Counter.builder(COMMISSIONS)
                    .description("Commissions créées, par modèle de rémunération")
                    .tag("modele", modele.name())
                    .register(registry));
        }

        for (DecisionCommission decision : DecisionCommission.values()) {
            decisions.put(decision, Counter.builder(COMMISSIONS_DECISIONS)
                    .description("Décisions des marques sur les commissions")
                    .tag("decision", decision.value())
                    .register(registry));
        }

        // Seulement les 7 combinaisons qui ont un sens (et non 3 x 6 = 18) :
        // accepte et doublon n'ont pas de raison, refuse en a toujours une.
        postbackTimer(PostbackResultat.ACCEPTE, PostbackRaison.AUCUNE);
        postbackTimer(PostbackResultat.DOUBLON, PostbackRaison.AUCUNE);
        for (PostbackRaison raison : PostbackRaison.values()) {
            if (raison != PostbackRaison.AUCUNE) {
                postbackTimer(PostbackResultat.REFUSE, raison);
            }
        }
    }

    // ---------------- Clics ----------------

    /** Un clic enregistré. Compté seulement si la transaction est validée. */
    public void clicEnregistre(boolean facturable) {
        Counter counter = facturable ? clicsFacturables : clicsNonFacturables;
        afterCommit(counter::increment);
    }

    // ---------------- Postbacks ----------------

    /** Démarre le chronomètre d'un postback : on ne connaît pas encore son issue. */
    public Timer.Sample startPostback() {
        return Timer.start(registry);
    }

    /**
     * Arrête le chronomètre avec l'issue du postback.
     *
     * <p>Enregistré TOUT DE SUITE, pas après le commit : un refus lance une exception
     * qui annule la transaction ; attendre le commit ferait disparaître tous les refus.
     * La décision est l'événement, qu'elle écrive en base ou non.</p>
     */
    public void postbackTraite(Timer.Sample sample, PostbackResultat resultat, PostbackRaison raison) {
        sample.stop(postbackTimer(resultat, raison));
    }

    /** Un postback arrêté par la limite de débit, avant tout traitement. */
    public void postbackLimite() {
        postbacksLimites.increment();
    }

    // ---------------- Commissions ----------------

    /** Une commission créée. Comptée seulement si la transaction est validée. */
    public void commissionCreee(ModeleCommission modele) {
        afterCommit(commissions.get(modele)::increment);
    }

    /** La marque a validé ou refusé une commission. Comptée seulement si la transaction est validée. */
    public void commissionDecidee(DecisionCommission decision) {
        afterCommit(decisions.get(decision)::increment);
    }

    // ---------------- Interne ----------------

    private Counter clicCounter(boolean facturable) {
        return Counter.builder(CLICS)
                .description("Clics sur les liens d'affiliation")
                .tag("facturable", String.valueOf(facturable))
                .register(registry);
    }

    private Timer postbackTimer(PostbackResultat resultat, PostbackRaison raison) {
        // computeIfAbsent : une combinaison imprévue est créée à la volée plutôt que de faire
        // échouer un postback ; elle reste bornée (3 x 6 au maximum).
        return postbacks.computeIfAbsent(resultat.value() + "|" + raison.name(), key ->
                Timer.builder(POSTBACKS)
                        .description("Déclarations de postback : nombre et durée de traitement")
                        .tag("resultat", resultat.value())
                        .tag("raison", raison.name())
                        .register(registry));
    }

    /**
     * Un compteur ne sait pas faire de rollback. Dans une transaction, on attend donc le commit :
     * une commission annulée (budget épuisé, erreur) ne doit pas être comptée.
     * Hors transaction (tests unitaires), on compte tout de suite.
     */
    private static void afterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }
}
