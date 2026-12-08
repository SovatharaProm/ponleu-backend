package com.ponleu.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public record AssignCommunesRequest(@NotEmpty @Size(max = 200) List<@NotNull @Pattern(regexp = "^[0-9]{6}$") String> communeCodes) {
}
