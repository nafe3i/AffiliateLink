package com.affiliatelink.affiliate.observability;

import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * SimpleMeterRegistry : un vrai registre Micrometer, en mémoire, sans Spring.
 * On lit les compteurs comme le ferait /actuator/metrics.
 */
class AffiliateMetricsTest {

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final AffiliateMetrics metrics = new AffiliateMetrics(registry);

    @AfterEach
    void clearTransactionSimulation() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    private double count(String name, String tagKey, String tagValue) {
        return registry.get(name).tag(tagKey, tagValue).counter().count();
    }

    @Test
    void allBusinessMetricsShouldExistAtZeroFromStartup() {
        assertThat(count(AffiliateMetrics.CLICS, "facturable", "true")).isZero();
        assertThat(count(AffiliateMetrics.CLICS, "facturable", "false")).isZero();
        assertThat(registry.get(AffiliateMetrics.POSTBACKS_LIMITES).counter().count()).isZero();
        assertThat(count(AffiliateMetrics.COMMISSIONS, "modele", "CPA")).isZero();
        assertThat(count(AffiliateMetrics.COMMISSIONS_DECISIONS, "decision", "refusee")).isZero();
        assertThat(registry.get(AffiliateMetrics.POSTBACKS)
                .tag("resultat", "refuse").tag("raison", "BUDGET_EPUISE").timer().count()).isZero();
        // Seulement les 7 combinaisons qui ont un sens (accepte, doublon, et refuse x 5 raisons).
        assertThat(registry.get(AffiliateMetrics.POSTBACKS).timers()).hasSize(7);
    }

    @Test
    void clicShouldBeCountedUnderItsBillableTag() {
        metrics.clicEnregistre(true);
        metrics.clicEnregistre(true);
        metrics.clicEnregistre(false);

        assertThat(count(AffiliateMetrics.CLICS, "facturable", "true")).isEqualTo(2);
        assertThat(count(AffiliateMetrics.CLICS, "facturable", "false")).isEqualTo(1);
    }

    @Test
    void postbackShouldBeTimedUnderItsResultAndReason() {
        Timer.Sample sample = metrics.startPostback();
        metrics.postbackTraite(sample, PostbackResultat.REFUSE, PostbackRaison.FENETRE_DEPASSEE);

        Timer timer = registry.get(AffiliateMetrics.POSTBACKS)
                .tag("resultat", "refuse").tag("raison", "FENETRE_DEPASSEE").timer();
        assertThat(timer.count()).isEqualTo(1);
        // Les autres issues ne bougent pas.
        assertThat(registry.get(AffiliateMetrics.POSTBACKS)
                .tag("resultat", "accepte").tag("raison", "AUCUNE").timer().count()).isZero();
    }

    @Test
    void rateLimitedPostbackShouldBeCountedWithoutAnyTag() {
        metrics.postbackLimite();

        assertThat(registry.get(AffiliateMetrics.POSTBACKS_LIMITES).counter().count()).isEqualTo(1);
        assertThat(registry.get(AffiliateMetrics.POSTBACKS_LIMITES).counter().getId().getTags()).isEmpty();
    }

    @Test
    void commissionAndDecisionShouldBeCountedUnderTheirTag() {
        metrics.commissionCreee(ModeleCommission.CPA);
        metrics.commissionDecidee(DecisionCommission.VALIDEE);

        assertThat(count(AffiliateMetrics.COMMISSIONS, "modele", "CPA")).isEqualTo(1);
        assertThat(count(AffiliateMetrics.COMMISSIONS, "modele", "CPC")).isZero();
        assertThat(count(AffiliateMetrics.COMMISSIONS_DECISIONS, "decision", "validee")).isEqualTo(1);
    }

    @Test
    void inATransactionACommissionShouldBeCountedOnlyAfterTheCommit() {
        // Simule une transaction en cours, comme Spring le fait pour un @Transactional.
        TransactionSynchronizationManager.initSynchronization();

        metrics.commissionCreee(ModeleCommission.CPL);
        assertThat(count(AffiliateMetrics.COMMISSIONS, "modele", "CPL")).isZero();   // pas encore

        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        assertThat(count(AffiliateMetrics.COMMISSIONS, "modele", "CPL")).isEqualTo(1);
    }

    @Test
    void aRolledBackCommissionShouldNeverBeCounted() {
        TransactionSynchronizationManager.initSynchronization();

        metrics.commissionCreee(ModeleCommission.CPC);
        // Rollback : Spring appelle afterCompletion(ROLLED_BACK), jamais afterCommit.
        TransactionSynchronizationManager.getSynchronizations()
                .forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

        assertThat(count(AffiliateMetrics.COMMISSIONS, "modele", "CPC")).isZero();
    }

    @Test
    void bothCpaVariantsShouldBeGroupedUnderCpa() {
        assertThat(ModeleCommission.fromPayoutModel("CPA_FIXED")).isEqualTo(ModeleCommission.CPA);
        assertThat(ModeleCommission.fromPayoutModel("CPA_PERCENT")).isEqualTo(ModeleCommission.CPA);
        assertThat(ModeleCommission.fromPayoutModel("CPC")).isEqualTo(ModeleCommission.CPC);
        assertThatThrownBy(() -> ModeleCommission.fromPayoutModel("INCONNU"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
