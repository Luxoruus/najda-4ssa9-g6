package com.najda.incident.dto;

import jakarta.validation.constraints.Size;

/** Motif facultatif d'une annulation ou d'une cloture. */
public record CancelRequest(@Size(max = 500) String reason) {
}
