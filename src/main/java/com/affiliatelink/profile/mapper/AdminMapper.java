package com.affiliatelink.profile.mapper;

import com.affiliatelink.profile.dto.adminDto.AdminResponseDTO;
import com.affiliatelink.profile.entity.Admin;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface AdminMapper {

    AdminResponseDTO toResponse(Admin admin);
}