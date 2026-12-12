package com.takas.domain.event;

import com.takas.domain.trade.TradeOffer;
import java.time.Instant;

public record TradeCompleted(TradeOffer offer, Instant occurredAt) implements DomainEvent { }
