package com.takas.adapter.persistence;

import com.takas.application.port.WalletPort;
import com.takas.domain.model.Money;
import com.takas.domain.model.User;
import com.takas.domain.model.Wallet;
import java.util.HashMap;
import java.util.Map;

/** <<ConcreteColleague>> – WalletPort'un bellek içi uygulaması (Görev 2 – Furkan). */
public class InMemoryWalletAdapter implements WalletPort {
    private final Map<String, Wallet> wallets = new HashMap<>();

    public void register(Wallet wallet) { wallets.put(wallet.owner().id(), wallet); }

    @Override public void hold(User user, Money amount)    { walletOf(user).hold(amount); }

    @Override public void release(User user, Money amount) { walletOf(user).release(amount); }

    @Override public void transfer(User from, User to, Money amount) {
        walletOf(from).withdraw(amount);
        walletOf(to).deposit(amount);
    }

    private Wallet walletOf(User user) {
        Wallet wallet = wallets.get(user.id());
        if (wallet == null) throw new IllegalArgumentException("Cüzdan bulunamadı: " + user.id());
        return wallet;
    }
}
