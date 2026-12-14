package com.takas.domain.trade;

import com.takas.domain.model.Money;

/** Sabit komisyon: sözleşmeden bağımsız olarak amount. */
public class FixedCommission implements CommissionRule {
    private final Money amount;

    public FixedCommission(Money amount) {
        if (amount == null) throw new IllegalArgumentException("Komisyon tutarı boş olamaz");
        this.amount = amount;
    }

    @Override
    public Money calculate(TradeContract contract) { return amount; }

    public Money amount() { return amount; }
}
