package com.krikbuzz.live.prediction.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

public record PredictionRequest(

        @NotNull
        @Min(1)
        @Max(2)
        Integer innings,

        @NotNull
        @Positive
        Integer over,

        @NotBlank
        @Pattern(regexp = "0-5|6-10|11\\+")
        String bucket,

        @Positive
        Integer cycleNumber

) {
}