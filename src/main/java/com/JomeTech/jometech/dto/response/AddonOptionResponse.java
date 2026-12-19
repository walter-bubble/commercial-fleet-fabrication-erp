package com.JomeTech.jometech.dto.response;

import java.math.BigDecimal;
import java.util.UUID;

public record AddonOptionResponse(
        UUID id,
        String name,
        String description,
        BigDecimal unitPrice,
        boolean active
) {
}
