package com.JomeTech.jometech.dto.request;

import com.JomeTech.jometech.enums.RepairCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateRepairRequest(
        @NotBlank(message = "Vehicle model is required")
        @Size(max = 80)
        String vehicleModel,

        @Size(max = 20)
        String registrationNumber,

        @Size(max = 50)
        String chassisNumber,

        @NotEmpty(message = "Select at least one repair category")
        List<RepairCategory> repairCategories,

        @NotBlank(message = "Problem description is required")
        @Size(max = 1000)
        String problemDescription
) {
}
