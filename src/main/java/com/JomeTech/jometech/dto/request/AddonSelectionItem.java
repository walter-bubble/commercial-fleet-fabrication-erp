package com.JomeTech.jometech.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.UUID;

public record AddonSelectionItem(
        @NotNull
        UUID addonOptionId,

        @NotNull @Positive
        Integer quantity
) {
}
