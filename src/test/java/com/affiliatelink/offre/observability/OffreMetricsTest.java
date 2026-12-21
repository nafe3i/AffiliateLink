package com.affiliatelink.offre.observability;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OffreMetricsTest {

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final OffreMetrics metrics = new OffreMetrics(registry);

    private double count(String cause) {
        return registry.get(OffreMetrics.CAMPAGNES_PAUSES).tag("cause", cause).counter().count();
    }

    @Test
    void bothCausesShouldExistAtZeroFromStartup() {
        assertThat(count("budget_epuise")).isZero();
        assertThat(count("advertiser_suspendu")).isZero();
    }

    @Test
    void aSuspendedAdvertiserShouldCountEachOfItsPausedCampaigns() {
        metrics.campagnesMisesEnPause(CausePause.ADVERTISER_SUSPENDU, 3);
        metrics.campagnesMisesEnPause(CausePause.BUDGET_EPUISE, 1);

        assertThat(count("advertiser_suspendu")).isEqualTo(3);
        assertThat(count("budget_epuise")).isEqualTo(1);
    }

    @Test
    void zeroPausedCampaignShouldChangeNothing() {
        metrics.campagnesMisesEnPause(CausePause.ADVERTISER_SUSPENDU, 0);

        assertThat(count("advertiser_suspendu")).isZero();
    }
}
