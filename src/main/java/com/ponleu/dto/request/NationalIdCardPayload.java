package com.ponleu.dto.request;

import jakarta.validation.Valid;

public record NationalIdCardPayload(@Valid ImagePayload front, @Valid ImagePayload back) {
}
