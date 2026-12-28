package com.takas.adapter.security;

import com.takas.application.port.SecurityPort;
import com.takas.domain.model.User;
import com.takas.domain.trade.TradeOffer;
import java.util.HashSet;
import java.util.Set;

/** <<ConcreteColleague>> – SecurityPort'un sahte uygulaması: işaretli kullanıcılar için verify false (Görev 2 – Furkan). */
public class FakeSecurityAdapter implements SecurityPort {
    private final Set<String> suspiciousUserIds = new HashSet<>();

    public void markSuspicious(User user) { suspiciousUserIds.add(user.id()); }

    public void clearSuspicious(User user) { suspiciousUserIds.remove(user.id()); }

    @Override public boolean verify(User user, TradeOffer offer) { return !suspiciousUserIds.contains(user.id()); }
}
