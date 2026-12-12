package com.takas.domain.model;

import java.math.BigDecimal;

public record Money(BigDecimal amount, String currency) {
    public static Money of(double amount, String currency) {
        return new Money(BigDecimal.valueOf(amount), currency);
    }
    public Money add(Money other)      { sameCurrency(other); return new Money(amount.add(other.amount), currency); }
    public Money subtract(Money other) { sameCurrency(other); return new Money(amount.subtract(other.amount), currency); }
    public boolean isLessThan(Money other) { sameCurrency(other); return amount.compareTo(other.amount) < 0; }
    private void sameCurrency(Money other) {
        if (!currency.equals(other.currency)) throw new IllegalArgumentException("Para birimleri farklı");
    }
}
