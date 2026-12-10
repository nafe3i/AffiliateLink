package com.affiliatelink.offre.mapper;

import com.affiliatelink.offre.CampaignInfo;
import com.affiliatelink.offre.dto.CampagneResponse;
import com.affiliatelink.offre.entity.Campagne;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface CampagneMapper {

    @Mapping(target = "offreId", source = "offre.id")
    CampagneResponse toResponse(Campagne campagne);

    List<CampagneResponse> toResponses(
            List<Campagne> campagnes
    );

    // Vue publique pour les autres modules (OfferApi).
    // - id, payoutValue : même nom des deux côtés -> associés automatiquement ;
    // - status, payoutModel : enum -> String, MapStruct appelle .name() tout seul ;
    // - offreId, advertiserId, landingUrl : ils sont dans l'OFFRE, pas dans la campagne,
    //   d'où le chemin "offre.xxx" (campagne.getOffre().getXxx()).
    // L'offre est chargée en LAZY : ça marche car getCampaign est @Transactional.
    @Mapping(target = "offreId", source = "offre.id")
    @Mapping(target = "advertiserId", source = "offre.advertiserId")
    @Mapping(target = "landingUrl", source = "offre.landingUrl")
    CampaignInfo toCampaignInfo(Campagne campagne);
}