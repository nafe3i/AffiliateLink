package com.affiliatelink.offre.dto;

import com.affiliatelink.offre.entity.enums.CampagneStatus;

public record CampagneStats(String title, CampagneStatus status, String offreTitle) {
}
