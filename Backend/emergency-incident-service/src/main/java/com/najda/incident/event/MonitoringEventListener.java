package com.najda.incident.event;

import com.najda.incident.config.RabbitConfig;
import com.najda.incident.service.AlertService;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/** FallDetected, VitalSignAbnormal, SosTriggered publies par Health Monitoring (Samar). */
@Component
@RequiredArgsConstructor
public class MonitoringEventListener {

    private final AlertService alertService;

    @RabbitListener(queues = RabbitConfig.MONITORING_QUEUE)
    public void onMonitoringEvent(MonitoringEvent event) {
        alertService.handleMonitoringEvent(event);
    }
}
