package com.takas.application.notification;

import com.takas.application.port.EventPublisher;
import com.takas.domain.event.PriceDropped;
import com.takas.domain.model.Item;
import com.takas.domain.model.Money;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/** Eşya fiyatını izler; fiyat düştüyse PriceDropped yayınlar. (Görev 3 – Bera) */
public class PriceTracker {
    private final EventPublisher publisher;
    private final Map<Item, Money> lastPrices = new HashMap<>();

    public PriceTracker(EventPublisher publisher) { this.publisher = publisher; }

    public void updatePrice(Item item, Money newPrice) {
        if (item == null || newPrice == null) throw new IllegalArgumentException("Eşya ve fiyat boş olamaz");
        Money oldPrice = lastPrices.getOrDefault(item, item.marketValue());
        lastPrices.put(item, newPrice);
        if (newPrice.isLessThan(oldPrice)) {
            publisher.publish(new PriceDropped(item, oldPrice, newPrice, Instant.now()));
        }
    }
}
