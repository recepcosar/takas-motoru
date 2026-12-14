package com.takas.adapter.notification;

import com.takas.application.notification.Watchlist;
import com.takas.application.port.EventSubscriber;
import com.takas.domain.event.DomainEvent;

/** Observer kalıbı – <<ConcreteObserver>> (Görev 3 – Bera). Konsola "[WebSocket] ..." yazar. */
public class WebSocketNotifier implements EventSubscriber {
    private static final String PREFIX = "[WebSocket]";
    private final Watchlist watchlist;

    public WebSocketNotifier(Watchlist watchlist) { this.watchlist = watchlist; }

    @Override
    public void onEvent(DomainEvent event) { NotificationSupport.dispatch(event, watchlist, PREFIX); }
}
