package com.najda.notification.repository;

import com.najda.notification.entity.NotificationTemplate;
import com.najda.notification.entity.enums.Channel;
import com.najda.notification.entity.enums.RecipientRole;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface NotificationTemplateRepository extends MongoRepository<NotificationTemplate, String> {

    List<NotificationTemplate> findByEventTypeAndActiveTrue(String eventType);

    boolean existsByEventTypeAndRecipientRoleAndChannel(String eventType, RecipientRole role, Channel channel);
}
