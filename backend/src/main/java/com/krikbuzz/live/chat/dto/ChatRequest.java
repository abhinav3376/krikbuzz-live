
package com.krikbuzz.live.chat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatRequest(

        @NotBlank(message = "Chat message cannot be empty")
        @Size(
                max = 500,
                message = "Chat message cannot exceed 500 characters"
        )
        String text

) {
}
