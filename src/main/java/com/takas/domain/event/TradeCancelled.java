package com.takas.domain.event;

import com.takas.domain.trade.TradeOffer;
import java.time.Instant;

public record TradeCancelled(TradeOffer offer, String reason, Instant occurredAt) implements DomainEvent { }
