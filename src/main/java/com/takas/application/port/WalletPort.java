package com.takas.application.port;

import com.takas.domain.model.Money;
import com.takas.domain.model.User;

/** 🔒 ORTAK – Mediator'ın <<Colleague>>'ı. Uygulaması: Furkan (adapter/persistence). */
public interface WalletPort {
    void hold(User user, Money amount);
    void release(User user, Money amount);
    void transfer(User from, User to, Money amount);
}
