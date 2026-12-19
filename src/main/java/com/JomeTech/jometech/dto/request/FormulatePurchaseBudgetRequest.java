package com.JomeTech.jometech.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record FormulatePurchaseBudgetRequest(
        @NotBlank(message = "Supplier name is required")
        String supplierName,

        @NotBlank(message = "Supplier M-Pesa phone or Paybill is required")
        String supplierPhoneOrPaybill,

        @NotEmpty(message = "Item prices are required")
        @Valid
        List<BudgetItemPriceRequest> itemPrices
) {
}
