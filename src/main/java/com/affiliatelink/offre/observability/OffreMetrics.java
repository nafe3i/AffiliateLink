package com.affiliatelink.offre.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.Map;

/**
 * Métriques métier du module offre (brief 3, US5).
 *
 * <p>Le nom commence par "affiliate." comme les autres : c'est le préfixe de l'APPLICATION
 * dans Grafana, pas celui d'un module. Mais la mise en pause est décidée ici, dans offre :
 * c'est donc offre qui la compte. Le module affiliate ne pourrait pas le faire sans
 * dépendre de l'intérieur du module offre (règle de Spring Modulith).</p>
 */
@Component
public class OffreMetrics {

    static final String CAMPAGNES_PAUSES = "affiliate.campagnes.pauses";

    private final Map<CausePause, Counter> pauses = new EnumMap<>(CausePause.class);

    public OffreMetrics(MeterRegistry registry) {
        for (CausePause cause : CausePause.values()) {
            pauses.put(cause, Counter.builder(CAMPAGNES_PAUSES)
                    .description("Campagnes mises en pause automatiquement, par cause")
                    .tag("cause", cause.value())
                    .register(registry));
        }
    }

    /**
     * Des campagnes viennent d'être mises en pause. À appeler APRÈS le commit
     * (CampagneServiceImpl le fait dans logAfterCommit) : une pause annulée ne compte pas.
     *
     * @param nombre plusieurs campagnes à la fois quand une marque est suspendue
     */
    public void campagnesMisesEnPause(CausePause cause, int nombre) {
        if (nombre > 0) {
            pauses.get(cause).increment(nombre);
        }
    }
}
