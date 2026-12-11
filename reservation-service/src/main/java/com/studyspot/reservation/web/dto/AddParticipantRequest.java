package com.studyspot.reservation.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AddParticipantRequest(
        @NotBlank @Size(max = 100) String name) {
}
