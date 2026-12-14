package com.takas.application.matching;

import com.takas.domain.model.Item;
import com.takas.domain.trade.TradeOffer;
import java.util.List;

/** <<ConcreteStrategy>> – Teklif edilen eşyaların istenen nadirlikte ya da üstünde olma oranı. */
public class RarityScorer implements MatchScorer {
    @Override
    public double score(TradeOffer offer, MatchCriteria criteria) {
        List<Item> items = offer.contract().offeredItems();
        if (items.isEmpty()) return 0.0;
        long ok = items.stream().filter(i -> i.rarity().compareTo(criteria.wantedRarity()) >= 0).count();
        return (double) ok / items.size();
    }

    @Override
    public double weight() { return 0.4; }
}
