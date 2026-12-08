package com.ponleu.dto.request;

import com.ponleu.enums.TaskOutcome;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CloseRequest(
        @NotNull TaskOutcome outcome,
        @NotBlank @Size(max = 1000) String remarks,
        @Pattern(regexp = "^TSK-[0-9]{8}$") String duplicateOfTaskNumber) {
}
