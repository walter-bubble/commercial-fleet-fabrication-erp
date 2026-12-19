package com.JomeTech.jometech.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record CreatePurchaseRequisitionRequest(
        String suggestedSupplierName,

        @NotEmpty(message = "Requisition must contain at least one item")
        @Valid
        List<RequisitionItemRequest> items
) {
}
