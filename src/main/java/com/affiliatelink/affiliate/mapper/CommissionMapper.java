package com.affiliatelink.affiliate.mapper;

import com.affiliatelink.affiliate.dto.CommissionResponse;
import com.affiliatelink.affiliate.entity.Commission;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface CommissionMapper {

    CommissionResponse toResponse(Commission commission);
}
