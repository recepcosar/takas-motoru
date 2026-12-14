package com.takas.domain.trade;

import com.takas.domain.model.Money;

/** <<Strategy>> – Takas sözleşmesinin komisyonunu hesaplar. */
public interface CommissionRule {
    Money calculate(TradeContract contract);
}
