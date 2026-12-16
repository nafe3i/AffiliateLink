package com.affiliatelink.affiliate.mapper;

import com.affiliatelink.affiliate.dto.ConversionResponse;
import com.affiliatelink.affiliate.entity.Conversion;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ConversionMapper {

    // La commission n'est pas dans l'entité Conversion : le service l'ajoute (withCommission).
    @Mapping(target = "commission", ignore = true)
    ConversionResponse toResponse(Conversion conversion);
}
