package com.affiliatelink.profile.dto.adminDto;

import com.affiliatelink.profile.entity.enums.ProfileStatus;

import java.time.Instant;

public record AdminResponseDTO(
        Long id,
        String email,
        ProfileStatus status,
        Instant createdAt
) {
}