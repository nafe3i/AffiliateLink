package com.affiliatelink.affiliate.dto;

import com.affiliatelink.affiliate.entity.Conversion;
import com.affiliatelink.affiliate.entity.enums.ConversionType;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.UUID;

public record PostbackRequest(

        @NotNull(message = "L'identifiant du clic est obligatoire")
        UUID clickId,

        @NotBlank(message = "Le numéro de commande est obligatoire")
        @Size(max = Conversion.ORDER_NUMBER_MAX_LENGTH,
                message = "Le numéro de commande est trop long")
        String orderNumber,

        @NotNull(message = "Le type de conversion est obligatoire")
        ConversionType type,

        @Positive(message = "Le montant de la vente doit être positif")
        @Digits(integer = 12, fraction = 2, message = "Le montant de la vente est invalide")
        BigDecimal saleAmount
) {
}
