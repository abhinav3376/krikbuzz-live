package com.krikbuzz.live.ask.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AskRequest(

        @NotBlank(message = "Question is required")
        @Size(
                max = 300,
                message = "Question must not exceed 300 characters"
        )
        String question

) {
}