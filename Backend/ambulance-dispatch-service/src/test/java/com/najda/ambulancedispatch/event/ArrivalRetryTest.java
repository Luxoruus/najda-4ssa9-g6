package com.najda.ambulancedispatch.event;

import com.najda.ambulancedispatch.repository.ProcessedEventRepository;
import com.najda.ambulancedispatch.service.DispatchService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ArrivalRetryTest {

    private final DispatchService service = mock(DispatchService.class);
    private final ProcessedEventRepository processed = mock(ProcessedEventRepository.class);
    private final DispatchEventListener listener = new DispatchEventListener(service, processed);

    private final AmbulanceArrivedEvent event =
            new AmbulanceArrivedEvent("evt-1", 3L, 7L, null, "9", 36.8, 10.1, "HOSPITAL");

    @Test
    @DisplayName("Conflit persistant : l'exception remonte et l'événement n'est pas marqué traité")
    void persistentConflict_isRethrownForRedelivery() {
        doThrow(new OptimisticLockingFailureException("conflit"))
                .when(service).handleAmbulanceArrived(3L, 7L, null, "HOSPITAL", "9");

        assertThatThrownBy(() -> listener.onAmbulanceArrived(event))
                .isInstanceOf(OptimisticLockingFailureException.class);

        verify(service, times(5)).handleAmbulanceArrived(3L, 7L, null, "HOSPITAL", "9");
        verify(processed, never()).save(any());
    }
}
