package com.takas.domain.trade;

import java.time.Instant;

/** Süre şartı: şu an expiresAt'ten önceyse sağlanır. */
public class ExpiryCondition implements Condition {
    private final Instant expiresAt;

    public ExpiryCondition(Instant expiresAt) {
        if (expiresAt == null) throw new IllegalArgumentException("Bitiş zamanı boş olamaz");
        this.expiresAt = expiresAt;
    }

    @Override
    public boolean isSatisfiedBy(TradeContract contract) { return Instant.now().isBefore(expiresAt); }

    @Override
    public String failureReason() { return "süre doldu"; }

    public Instant expiresAt() { return expiresAt; }
}
