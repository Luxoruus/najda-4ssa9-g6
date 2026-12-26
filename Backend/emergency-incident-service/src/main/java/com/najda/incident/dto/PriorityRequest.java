package com.najda.incident.dto;

import com.najda.incident.entity.enums.Priority;
import jakarta.validation.constraints.NotNull;

public record PriorityRequest(@NotNull Priority priority) {
}
