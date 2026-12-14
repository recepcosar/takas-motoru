package com.takas.adapter.persistence;

import com.takas.application.port.TradeRepository;
import com.takas.domain.trade.TradeOffer;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** <<Adapter>> – TradeRepository'nin bellek içi uygulaması (Görev 2 – Furkan). */
public class InMemoryTradeRepository implements TradeRepository {
    private final Map<String, TradeOffer> offers = new HashMap<>();

    @Override public void save(TradeOffer offer) { offers.put(offer.id(), offer); }

    @Override public Optional<TradeOffer> findById(String id) { return Optional.ofNullable(offers.get(id)); }
}
