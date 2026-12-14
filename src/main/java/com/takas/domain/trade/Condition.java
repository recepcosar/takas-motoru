package com.takas.domain.trade;

/** <<Strategy>> – Takas şartı: sözleşme bu şartı sağlıyor mu? */
public interface Condition {
    boolean isSatisfiedBy(TradeContract contract);
}
