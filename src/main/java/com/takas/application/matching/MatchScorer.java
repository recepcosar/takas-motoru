package com.takas.application.matching;

import com.takas.domain.trade.TradeOffer;

/** Strateji kalıbı – <<Strategy>> (Görev 3 – Bera). Yeni kriter = bu arayüzü uygulayan yeni sınıf. */
public interface MatchScorer {
    /** @return 0 ile 1 arasında puan */
    double score(TradeOffer offer, MatchCriteria criteria);

    /** @return toplam puandaki ağırlık */
    double weight();
}
