package com.JomeTech.jometech.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateChassisModelRequest(

        @NotBlank(message = "Manufacturer is required")
        @Size(max=50)
        String manufacturer,

        @NotBlank(message = "model name is required")
        @Size(max = 50)
        String modelName,

        @Size(max = 30)
        String tonnageCapacity
) {
}
