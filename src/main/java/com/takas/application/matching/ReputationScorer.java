package com.takas.application.matching;

import com.takas.domain.trade.TradeOffer;

/** <<ConcreteStrategy>> – Teklif sahibinin itibarı / 100 (0–1 aralığına kırpılır). */
public class ReputationScorer implements MatchScorer {
    @Override
    public double score(TradeOffer offer, MatchCriteria criteria) {
        double s = offer.contract().proposer().reputation() / 100.0;
        return Math.max(0.0, Math.min(1.0, s));
    }

    @Override
    public double weight() { return 0.2; }
}
