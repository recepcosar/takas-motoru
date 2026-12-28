package com.takas.domain.trade;

import com.takas.domain.model.Item;
import com.takas.domain.model.Rarity;
import java.util.stream.Stream;

/** Nadirlik şartı: sözleşmedeki (teklif + istenen) tüm eşyalar en az minRarity olmalı. */
public class MinRarityCondition implements Condition {
    private final Rarity minRarity;

    public MinRarityCondition(Rarity minRarity) {
        if (minRarity == null) throw new IllegalArgumentException("Minimum nadirlik boş olamaz");
        this.minRarity = minRarity;
    }

    @Override
    public boolean isSatisfiedBy(TradeContract contract) {
        return Stream.concat(contract.offeredItems().stream(), contract.requestedItems().stream())
                .map(Item::rarity)
                .allMatch(r -> r.compareTo(minRarity) >= 0);
    }

    @Override
    public String failureReason() { return "nadirlik şartı sağlanmıyor"; }

    public Rarity minRarity() { return minRarity; }
}
