package com.najda.notification.service;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Toutes les 30 secondes : nouvelle tentative pour les notifications en echec (RETRYING). */
@Component
@RequiredArgsConstructor
public class RetryScheduler {

    private final NotificationService notificationService;

    @Scheduled(fixedDelay = 30000, initialDelay = 30000)
    public void retry() {
        notificationService.retryPending();
    }
}
