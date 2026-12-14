package com.takas.application.matching;

import com.takas.domain.trade.TradeOffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Strateji kalıbı – <<Context>> (Görev 3 – Bera). Puanlama mantığını scorer'lara bırakır. */
public class MatchmakingService {
    private final List<MatchScorer> scorers;
    private final double threshold;

    public MatchmakingService(List<MatchScorer> scorers, double threshold) {
        this.scorers = List.copyOf(scorers);
        this.threshold = threshold;
    }

    /** Ağırlıklı toplam puan; eşiğin altındakiler elenir; azalan sırada ilk limit kadarı döner. */
    public List<MatchScore> suggest(MatchCriteria criteria, List<TradeOffer> candidates, int limit) {
        if (candidates == null || candidates.isEmpty() || scorers.isEmpty() || limit <= 0) return List.of();

        double totalWeight = scorers.stream().mapToDouble(MatchScorer::weight).sum();
        if (totalWeight <= 0) return List.of();

        List<MatchScore> result = new ArrayList<>();
        for (TradeOffer offer : candidates) {
            double sum = 0.0;
            for (MatchScorer scorer : scorers) {
                sum += scorer.score(offer, criteria) * scorer.weight();
            }
            double score = sum / totalWeight; // ağırlıklar 1'e toplanmasa da puan 0–1 kalır
            if (score >= threshold) result.add(new MatchScore(offer, score));
        }
        result.sort(Comparator.comparingDouble(MatchScore::score).reversed());
        return List.copyOf(result.subList(0, Math.min(limit, result.size())));
    }
}
