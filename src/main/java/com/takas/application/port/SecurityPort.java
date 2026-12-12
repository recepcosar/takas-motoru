package com.takas.application.port;

import com.takas.domain.model.User;
import com.takas.domain.trade.TradeOffer;

/** 🔒 ORTAK – Mediator'ın <<Colleague>>'ı. Uygulaması: Furkan (adapter/security). */
public interface SecurityPort {
    boolean verify(User user, TradeOffer offer);
}
