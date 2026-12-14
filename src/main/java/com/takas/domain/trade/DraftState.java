package com.takas.domain.trade;

/** <<ConcreteState>> – Taslak. İzin verilen: submit() → Offered, cancel() → Cancelled. */
public class DraftState implements TradeState {
    @Override public String name() { return "Taslak"; }

    @Override public void submit(TradeOffer offer) { offer.changeState(new OfferedState()); }
    @Override public void cancel(TradeOffer offer) { offer.changeState(new CancelledState()); }
}
