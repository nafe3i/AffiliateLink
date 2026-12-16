package com.affiliatelink.offre;

import java.math.BigDecimal;

/**
 * Vue PUBLIQUE d'une campagne, exposée aux autres modules par {@link OfferApi}.
 *
 * <p><b>Pourquoi un record séparé de l'entité Campagne ?</b> Spring Modulith interdit aux
 * autres modules de toucher aux classes internes d'offre (entités, repositories).
 * Ce record est le « contrat » : on y met uniquement ce dont les autres modules ont besoin,
 * et l'entité peut évoluer librement derrière.</p>
 *
 * <p><b>Pourquoi des String pour status et payoutModel ?</b> Les enums CampagneStatus et
 * PayoutModel vivent dans {@code offre.entity.enums}, un paquet interne : les exposer ici
 * ferait dépendre affiliate d'un type interne d'offre (ModularityTest échouerait).
 * On transmet donc leur nom ({@code Enum.name()}).</p>
 *
 * @param id           identifiant de la campagne
 * @param offreId      offre à laquelle appartient la campagne
 * @param status       DRAFT, ACTIVE, PAUSED ou ENDED
 * @param advertiserId advertiser propriétaire de l'offre (US3 : propriété du postback)
 * @param landingUrl   page de destination de l'offre (US2 : cible de la redirection 302)
 * @param payoutModel  CPC, CPL, CPA_FIXED ou CPA_PERCENT (US3 : type déclaré, US4 : commission)
 * @param payoutValue  valeur de la rémunération ; BigDecimal car c'est de l'argent (US4)
 * @param budget       budget total de la campagne (US4 : plafond des commissions)
 * @param name         nom de la campagne (US6 : tableaux de bord)
 */
public record CampaignInfo(
        Long id,
        Long offreId,
        String status,
        Long advertiserId,
        String landingUrl,
        String payoutModel,
        BigDecimal payoutValue,
        BigDecimal budget,
        String name
) {
}
