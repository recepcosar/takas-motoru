package com.takas.application.port;

import com.takas.domain.event.DomainEvent;

/** 🔒 ORTAK – Observer kalıbı <<Observer>>. Uygulamaları: Bera (adapter/notification). */
public interface EventSubscriber {
    void onEvent(DomainEvent event);
}
