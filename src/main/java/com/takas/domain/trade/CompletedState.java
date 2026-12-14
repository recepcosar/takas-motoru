package com.takas.domain.trade;

/** <<ConcreteState>> – Tamamlandı. Son durum: tüm geçişler TradeState'in default'una kalır. */
public class CompletedState implements TradeState {
    @Override public String name() { return "Tamamlandı"; }
}
