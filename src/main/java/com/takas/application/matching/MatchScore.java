package com.takas.application.matching;

import com.takas.domain.trade.TradeOffer;

/** Bir teklifin toplam eşleşme puanı (0–1). (Görev 3 – Bera) */
public record MatchScore(TradeOffer offer, double score) { }
