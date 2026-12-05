package com.najda.notification.repository;

import com.najda.notification.entity.Notification;
import com.najda.notification.entity.enums.DeliveryStatus;
import com.najda.notification.entity.enums.RecipientRole;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Collection;
import java.util.List;

public interface NotificationRepository extends MongoRepository<Notification, String> {

    List<Notification> findAllByOrderByCreatedAtDesc();

    List<Notification> findByPatientIdOrderByCreatedAtDesc(Long patientId);

    List<Notification> findByRecipientRoleOrderByCreatedAtDesc(RecipientRole recipientRole);

    List<Notification> findByPatientIdAndRecipientRoleOrderByCreatedAtDesc(Long patientId, RecipientRole recipientRole);

    List<Notification> findByIncidentIdOrderByCreatedAtAsc(Long incidentId);

    List<Notification> findByStatusInAndAttemptsLessThan(Collection<DeliveryStatus> statuses, int attempts);
}
