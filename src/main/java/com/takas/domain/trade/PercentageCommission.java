package com.takas.domain.trade;

import com.takas.domain.model.Item;
import com.takas.domain.model.Money;
import java.math.BigDecimal;

/**
 * Yüzdelik komisyon: rate × işlem değeri.
 * İşlem değeri = teklif edilen eşyaların piyasa değeri + bakiye.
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
        return new Money(base.amount().multiply(rate), base.currency());
    }

    public BigDecimal rate() { return rate; }
}
