package com.JomeTech.jometech.dto.response;

import java.math.BigDecimal;
import java.util.UUID;

public record OrderAddonResponse(
        UUID id,
        UUID addonOptionId,
        String addonName,
        Integer quantity,
        BigDecimal lockedUnitPrice,
        BigDecimal subtotal
) {
}
