package com.affiliatelink.affiliate.mapper;

import com.affiliatelink.affiliate.dto.ConversionResponse;
import com.affiliatelink.affiliate.entity.Conversion;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface ConversionMapper {

    ConversionResponse toResponse(Conversion conversion);
}
