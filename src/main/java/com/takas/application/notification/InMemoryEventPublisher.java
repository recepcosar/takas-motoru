package com.takas.application.notification;

import com.takas.application.port.EventPublisher;
import com.takas.application.port.EventSubscriber;
import com.takas.domain.event.DomainEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Observer kalıbı – <<ConcreteSubject>> (Görev 3 – Bera). Sadece olayın kendi sınıfına abone olanlar çağrılır. */
public class InMemoryEventPublisher implements EventPublisher {
    private final Map<Class<? extends DomainEvent>, List<EventSubscriber>> subscribers = new HashMap<>();

    @Override
    public void subscribe(Class<? extends DomainEvent> eventType, EventSubscriber subscriber) {
        if (eventType == null || subscriber == null) {
            throw new IllegalArgumentException("Olay tipi ve abone boş olamaz");
        }
        subscribers.computeIfAbsent(eventType, k -> new ArrayList<>()).add(subscriber);
    }

    @Override
    public void publish(DomainEvent event) {
        if (event == null) throw new IllegalArgumentException("Olay boş olamaz");
        // Kopya üzerinde dolaşılır: bir abone onEvent içinde subscribe() çağırsa bile liste bozulmaz.
        List<EventSubscriber> targets = new ArrayList<>(subscribers.getOrDefault(event.getClass(), List.of()));
        for (EventSubscriber s : targets) {
            s.onEvent(event);
        }
    }
}
