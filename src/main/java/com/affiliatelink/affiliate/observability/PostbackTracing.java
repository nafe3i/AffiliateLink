package com.affiliatelink.affiliate.observability;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * Brief 3, US6 : ajoute la DÉCISION du postback à sa trace.
 *
 * <p>Spring MVC crée déjà le span de la requête ("http post /api/postbacks"). Seul, il dit
 * "combien de temps", pas "pourquoi". On lui ajoute des attributs métier : dans Grafana/Tempo,
 * on cherche alors les traces où {@code postback.raison = BUDGET_EPUISE}.</p>
 *
 * <p>Les identifiants (campagne, marque) sont permis ICI, pas dans les métriques : une trace
 * décrit UNE requête, elle ne crée pas de série temporelle (pas de problème de cardinalité).
 * Toujours aucune donnée personnelle.</p>
 */
@Component
public class PostbackTracing {

    private final Tracer tracer;

    // ObjectProvider : sans traçage (certains tests), on utilise un Tracer qui ne fait rien.
    public PostbackTracing(ObjectProvider<Tracer> tracer) {
        this.tracer = tracer.getIfAvailable(() -> Tracer.NOOP);
    }

    public void decision(PostbackResultat resultat, PostbackRaison raison, Long advertiserId, Long campaignId) {
        Span span = tracer.currentSpan();
        if (span == null) {
            return;   // pas de trace en cours (requête non échantillonnée, appel hors HTTP)
        }
        span.tag("postback.resultat", resultat.value());
        span.tag("postback.raison", raison.name());
        span.tag("affiliate.advertiser.id", String.valueOf(advertiserId));
        if (campaignId != null) {
            span.tag("affiliate.campaign.id", String.valueOf(campaignId));
        }
        // Un "event" = un instant marqué sur la ligne du temps du span.
        span.event("postback." + resultat.value());
    }
}
