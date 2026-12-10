package com.affiliatelink.affiliate.mapper;

import com.affiliatelink.affiliate.dto.ParticipationResponse;
import com.affiliatelink.affiliate.entity.Participation;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ParticipationMapper {
    @Mapping(target = "status", source = "statusParticipation")
    ParticipationResponse toResponse(Participation participation);

}
