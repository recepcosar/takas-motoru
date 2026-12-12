package com.takas.domain.trade;

/**
 * State kalıbı – <<State>> (Görev 1 – Recep)
 * Varsayılan olarak her geçiş hata fırlatır; somut durumlar sadece izin verdiği geçişleri override eder.
 */
public interface TradeState {
    String name();

    default void submit(TradeOffer offer)                         { throw new IllegalTransitionException(this, "submit"); }
    default void counter(TradeOffer offer, TradeContract newTerms) { throw new IllegalTransitionException(this, "counter"); }
    default void accept(TradeOffer offer)                         { throw new IllegalTransitionException(this, "accept"); }
    default void reject(TradeOffer offer)                         { throw new IllegalTransitionException(this, "reject"); }
    default void complete(TradeOffer offer)                       { throw new IllegalTransitionException(this, "complete"); }
    default void cancel(TradeOffer offer)                         { throw new IllegalTransitionException(this, "cancel"); }
}
