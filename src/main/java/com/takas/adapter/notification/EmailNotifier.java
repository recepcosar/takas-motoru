package com.takas.adapter.notification;

import com.takas.application.notification.Watchlist;
import com.takas.application.port.EventSubscriber;
import com.takas.domain.event.DomainEvent;

/** Observer kalıbı – <<ConcreteObserver>> (Görev 3 – Bera). Konsola "[E-posta] ..." yazar. */
public class EmailNotifier implements EventSubscriber {
    private static final String PREFIX = "[E-posta]";
    private final Watchlist watchlist;

    public EmailNotifier(Watchlist watchlist) { this.watchlist = watchlist; }

    @Override
    public void onEvent(DomainEvent event) { NotificationSupport.dispatch(event, watchlist, PREFIX); }
}
