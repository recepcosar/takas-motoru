package com.takas.application.matching;

import com.takas.domain.model.Money;
import com.takas.domain.model.Rarity;

/** Oyuncunun aradığı takas: istenen nadirlik ve fiyat aralığı. (Görev 3 – Bera) */
public record MatchCriteria(Rarity wantedRarity, Money minPrice, Money maxPrice) { }
