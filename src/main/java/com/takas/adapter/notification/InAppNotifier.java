package com.takas.adapter.notification;

import com.takas.application.notification.Watchlist;
import com.takas.application.port.EventSubscriber;
import com.takas.domain.event.DomainEvent;

/** Observer kalıbı – <<ConcreteObserver>> (Görev 3 – Bera). Konsola "[Uygulama içi] ..." yazar. */
public class InAppNotifier implements EventSubscriber {
    private static final String PREFIX = "[Uygulama içi]";
    private final Watchlist watchlist;

    public InAppNotifier(Watchlist watchlist) { this.watchlist = watchlist; }

    @Override
    public void onEvent(DomainEvent event) { NotificationSupport.dispatch(event, watchlist, PREFIX); }
}
