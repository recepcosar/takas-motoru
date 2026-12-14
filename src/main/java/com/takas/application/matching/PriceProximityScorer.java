package com.takas.application.matching;

import com.takas.domain.model.Item;
import com.takas.domain.trade.TradeOffer;
import java.math.BigDecimal;

/**
 * <<ConcreteStrategy>> – Teklif edilen eşyaların toplam piyasa değeri [minPrice, maxPrice] içindeyse 1;
 * aralığın dışına çıktıkça doğrusal azalır (uzaklık ≥ maxPrice ise 0). Para birimi uyuşmazsa 0.
 */
public class PriceProximityScorer implements MatchScorer {
    @Override
    public double score(TradeOffer offer, MatchCriteria criteria) {
        String currency = criteria.minPrice().currency();
        if (!currency.equals(criteria.maxPrice().currency())) return 0.0;

        BigDecimal total = BigDecimal.ZERO;
        for (Item item : offer.contract().offeredItems()) {
            if (!currency.equals(item.marketValue().currency())) return 0.0;
            total = total.add(item.marketValue().amount());
        }

        BigDecimal min = criteria.minPrice().amount();
        BigDecimal max = criteria.maxPrice().amount();
        BigDecimal distance = total.compareTo(min) < 0 ? min.subtract(total)
                            : total.compareTo(max) > 0 ? total.subtract(max)
                            : BigDecimal.ZERO;
        if (distance.signum() == 0) return 1.0;
        if (max.signum() <= 0) return 0.0;
        return Math.max(0.0, 1.0 - distance.doubleValue() / max.doubleValue());
    }

    @Override
    public double weight() { return 0.4; }
}
