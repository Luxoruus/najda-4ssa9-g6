package com.najda.incident.event;

import com.najda.incident.config.RabbitConfig;
import com.najda.incident.service.DispatchEventHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/** Evenements d'Ambulance & Dispatch (Meriem) et EtaUpdated de Live Tracking (Mohamed Dhia). */
@Component
@RequiredArgsConstructor
public class DispatchEventListener {

    private final DispatchEventHandler dispatchEventHandler;

    @RabbitListener(queues = RabbitConfig.DISPATCH_QUEUE)
    public void onDispatchEvent(DispatchEvent event) {
        dispatchEventHandler.handle(event);
    }
}
