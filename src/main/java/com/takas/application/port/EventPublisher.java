package com.takas.application.port;

import com.takas.domain.event.DomainEvent;

/** 🔒 ORTAK – Observer kalıbı <<Subject>>. Uygulaması: Bera (application/notification). */
public interface EventPublisher {
    void publish(DomainEvent event);
    void subscribe(Class<? extends DomainEvent> eventType, EventSubscriber subscriber);
}
