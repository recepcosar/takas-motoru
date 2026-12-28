package com.takas.domain.trade;

import com.takas.domain.model.Item;
import com.takas.domain.model.Money;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Yüzdelik komisyon: rate × işlem değeri.
 * İşlem değeri = teklif edilen eşyaların piyasa değeri + bakiye. Sonuç kuruşa yuvarlanır.
 */
public class PercentageCommission implements CommissionRule {
    private final BigDecimal rate;

    public PercentageCommission(BigDecimal rate) {
        if (rate == null || rate.signum() < 0) throw new IllegalArgumentException("Komisyon oranı negatif olamaz");
        this.rate = rate;
    }

    @Override
    public Money calculate(TradeContract contract) {
        Money base = contract.balance();
        for (Item item : contract.offeredItems()) {
            base = base.add(item.marketValue());
        }
        return new Money(base.amount().multiply(rate).setScale(2, RoundingMode.HALF_UP), base.currency());
    }

    public BigDecimal rate() { return rate; }
}
