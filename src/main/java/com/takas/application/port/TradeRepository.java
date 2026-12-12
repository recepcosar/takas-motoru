package com.takas.application.port;

import com.takas.domain.trade.TradeOffer;
import java.util.Optional;

/** 🔒 ORTAK – Uygulaması: Furkan (adapter/persistence). */
public interface TradeRepository {
    void save(TradeOffer offer);
    Optional<TradeOffer> findById(String id);
}
