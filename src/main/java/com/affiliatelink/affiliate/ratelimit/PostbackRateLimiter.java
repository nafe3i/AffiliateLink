package com.affiliatelink.affiliate.ratelimit;

import com.affiliatelink.affiliate.config.PostbackRateLimitProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Limite de débit du postback (US7) : au plus N déclarations par advertiser et par fenêtre.
 *
 * <p>Algorithme « fenêtre fixe » : la fenêtre d'un advertiser s'ouvre à sa première déclaration
 * et dure {@code window} ; au-delà de {@code maxRequests} dans la fenêtre, refus jusqu'à sa fin.</p>
 *
 * <p>Un compteur PAR advertiser : une marque qui dépasse sa limite ne bloque pas les autres.</p>
 *
 * <p>Concurrence : {@link ConcurrentMap#compute} est atomique pour une même clé. Deux déclarations
 * simultanées de la même marque passent l'une après l'autre dans le calcul : aucune ne peut lire
 * l'ancien compteur (pas de race condition), sans verrou global.</p>
 *
 * <p>Limite connue : les compteurs sont en mémoire, donc propres à UNE instance de l'application
 * et remis à zéro au redémarrage. Avec plusieurs instances, il faudrait un stockage partagé (Redis).</p>
 */
@Component
public class PostbackRateLimiter {

    private final int maxRequests;
    private final Duration window;
    private final Clock clock;
    private final ConcurrentMap<Long, Window> windows = new ConcurrentHashMap<>();

    @Autowired
    public PostbackRateLimiter(PostbackRateLimitProperties properties) {
        this(properties, Clock.systemUTC());
    }

    PostbackRateLimiter(PostbackRateLimitProperties properties, Clock clock) {
        this.maxRequests = properties.maxRequests();
        this.window = properties.window();
        this.clock = clock;
    }

    /**
     * Compte une déclaration de l'advertiser.
     *
     * @return 0 si elle est acceptée ; sinon le nombre de secondes à attendre (au moins 1)
     */
    public long tryAcquire(Long advertiserId) {
        Instant now = clock.instant();

        Window current = windows.compute(advertiserId, (id, previous) ->
                previous == null || previous.isOver(now, window)
                        ? new Window(now, 1)
                        : previous.next());

        if (current.count() <= maxRequests) {
            return 0;
        }
        Duration remaining = Duration.between(now, current.start().plus(window));
        // Arrondi au supérieur : « Retry-After: 0 » inviterait à renvoyer trop tôt.
        return Math.max(1, (remaining.toMillis() + 999) / 1000);
    }

    private record Window(Instant start, int count) {

        boolean isOver(Instant now, Duration window) {
            return !now.isBefore(start.plus(window));
        }

        Window next() {
            // Plafonné : un client qui insiste ne fait pas déborder l'entier.
            return new Window(start, count == Integer.MAX_VALUE ? count : count + 1);
        }
    }
}
