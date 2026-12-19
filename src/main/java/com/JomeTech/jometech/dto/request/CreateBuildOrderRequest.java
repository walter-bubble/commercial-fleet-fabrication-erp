package com.JomeTech.jometech.dto.request;

import com.JomeTech.jometech.enums.AxleConfiguration;
import com.JomeTech.jometech.enums.OrderType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record CreateBuildOrderRequest(
        @NotNull(message = "Order type is required")
        OrderType orderType,

        UUID chassisModelId,

        @Size(max = 80)
        String customVehicleModel,

        @Size(max = 20)
        String registrationNumber,

        @Size(max = 50)
        String chassisNumber,

        UUID bodyTypeId,

        UUID readyMadeBodyId,

        @Size(max = 80)
        String dimensions,

        @Size(max = 30)
        String steelGauge,

        @NotBlank(message = "Body color is required")
        @Size(max = 40)
        String bodyColor,

        @Size(max = 40)
        String cabinColor,

        AxleConfiguration axleConfiguration,

        @Size(max = 300)
        String axleConfigurationNotes,

        @Valid
        List<AddonSelectionItem> addons
) {
}
