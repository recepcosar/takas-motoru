package com.takas.domain.event;

import com.takas.domain.model.Item;
import com.takas.domain.model.Money;
import java.time.Instant;

public record PriceDropped(Item item, Money oldPrice, Money newPrice, Instant occurredAt) implements DomainEvent { }
