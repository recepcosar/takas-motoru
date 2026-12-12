package com.takas.domain.trade;

public class IllegalTransitionException extends RuntimeException {
    public IllegalTransitionException(TradeState state, String action) {
        super("'" + state.name() + "' durumunda '" + action + "' yapılamaz");
    }
}
