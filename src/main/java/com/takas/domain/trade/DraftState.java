package com.takas.domain.trade;

/** <<ConcreteState>> – TODO (Recep): submit() ve cancel() geçişlerini yaz. */
public class DraftState implements TradeState {
    @Override public String name() { return "Taslak"; }
}
