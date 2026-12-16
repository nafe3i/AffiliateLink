package com.affiliatelink.affiliate.dto;

import com.affiliatelink.affiliate.entity.Commission;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RejectCommissionRequest(

        @NotBlank(message = "Le motif du refus est obligatoire")
        @Size(max = Commission.REJECTION_REASON_MAX_LENGTH, message = "Le motif du refus est trop long")
        String reason
) {
}
