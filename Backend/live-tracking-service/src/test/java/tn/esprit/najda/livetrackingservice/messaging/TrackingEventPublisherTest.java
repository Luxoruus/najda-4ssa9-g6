package tn.esprit.najda.livetrackingservice.messaging;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import tn.esprit.najda.livetrackingservice.messaging.event.AmbulanceArrivedEvent;
import tn.esprit.najda.livetrackingservice.model.AmbulanceTracker;
import tn.esprit.najda.livetrackingservice.model.Location;
import tn.esprit.najda.livetrackingservice.model.TargetType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class TrackingEventPublisherTest {

    @ParameterizedTest
    @CsvSource(value = {"PATIENT,PATIENT", "HOSPITAL,HOSPITAL", "null,PATIENT"}, nullValues = "null")
    void publishAmbulanceArrived_includesTargetType(TargetType tracked, String published) {
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        TrackingEventPublisher publisher = new TrackingEventPublisher(rabbitTemplate);
        AmbulanceTracker tracker = AmbulanceTracker.builder().ambulanceId("1").targetType(tracked).build();
        tracker.updateLocation(Location.builder().latitude(36.8).longitude(10.1).build());

        publisher.publishAmbulanceArrived(tracker);

        ArgumentCaptor<Object> event = ArgumentCaptor.forClass(Object.class);
        verify(rabbitTemplate).convertAndSend(isNull(), isNull(), event.capture());
        assertEquals(published, ((AmbulanceArrivedEvent) event.getValue()).targetType());
    }
}
