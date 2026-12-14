package com.takas.domain.trade;

/**
 * <<ConcreteState>> – Eşya Kilitlendi. İzin verilen: complete() → Completed, cancel() → Cancelled.
 * Güvenlik onayı/reddi ve kilitlerin açılması TradeCoordinator'ın işi; burada sadece geçiş yapılır.
 */
public class ItemsLockedState implements TradeState {
    @Override public String name() { return "Eşya Kilitlendi"; }

    @Override public void complete(TradeOffer offer) { offer.changeState(new CompletedState()); }
    @Override public void cancel(TradeOffer offer)   { offer.changeState(new CancelledState()); }
}
