package com.takas.domain.trade;

/** <<ConcreteState>> – Teklif Edildi. İzin verilen: counter() → CounterOffered, accept() → ItemsLocked, reject() → Cancelled. */
public class OfferedState implements TradeState {
    @Override public String name() { return "Teklif Edildi"; }

    @Override public void counter(TradeOffer offer, TradeContract newTerms) {
        offer.replaceContract(newTerms);
        offer.changeState(new CounterOfferedState());
    }
    @Override public void accept(TradeOffer offer) { offer.changeState(new ItemsLockedState()); }
    @Override public void reject(TradeOffer offer) { offer.changeState(new CancelledState()); }
}
