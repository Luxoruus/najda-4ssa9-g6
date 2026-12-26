package com.najda.notification.service;

import com.najda.notification.entity.Notification;

/** Envoi d'une notification sur son canal. Une exception signifie un echec (nouvelle tentative plus tard). */
public interface ChannelSender {

    void send(Notification notification);
}
