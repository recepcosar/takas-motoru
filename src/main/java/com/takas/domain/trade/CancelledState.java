package com.takas.domain.trade;

/** <<ConcreteState>> – İptal Edildi. Son durum: tüm geçişler TradeState'in default'una kalır. */
public class CancelledState implements TradeState {
    @Override public String name() { return "İptal Edildi"; }
}
