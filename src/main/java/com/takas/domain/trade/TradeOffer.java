package com.takas.domain.trade;

import java.util.UUID;

/**
 * State kalıbı – <<Context>> (Görev 1 – Recep)
 * Bu metot imzaları 🔒 ORTAK: Furkan'ın TradeCoordinator'ı bunları çağırır. İmza değişikliği PR + 2 onayla.
 */
public class TradeOffer {
    private final String id = UUID.randomUUID().toString();
    private TradeContract contract;
    private TradeState state = new DraftState();

    public TradeOffer(TradeContract contract) { this.contract = contract; }

    public void submit()                          { state.submit(this); }
    public void counter(TradeContract newTerms)   { state.counter(this, newTerms); }
    public void accept()                          { state.accept(this); }
    public void reject()                          { state.reject(this); }
    public void complete()                        { state.complete(this); }
    public void cancel()                          { state.cancel(this); }

    // Sadece durum sınıfları kullanır (aynı paket)
    void changeState(TradeState next)             { this.state = next; }
    void replaceContract(TradeContract newTerms)  { this.contract = newTerms; }

    public String id()                { return id; }
    public TradeContract contract()   { return contract; }
    public TradeState state()         { return state; }
    public String stateName()         { return state.name(); }
}
