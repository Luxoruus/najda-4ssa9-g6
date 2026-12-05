package com.najda.notification.dto;

import com.najda.notification.entity.enums.Channel;
import com.najda.notification.entity.enums.RecipientRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Creation ou modification d'un modele de message (administrateur). */
public record TemplateRequest(
        @NotBlank String eventType,
        @NotNull RecipientRole recipientRole,
        @NotNull Channel channel,
        @NotBlank @Size(max = 120) String title,
        @NotBlank @Size(max = 500) String content,
        Boolean active) {
}
