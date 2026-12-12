package com.takas.domain.model;

public class Wallet {
    private final User owner;
    private Money balance;
    private Money held;

    public Wallet(User owner, Money initialBalance) {
        this.owner = owner;
        this.balance = initialBalance;
        this.held = new Money(java.math.BigDecimal.ZERO, initialBalance.currency());
    }

    public User owner()      { return owner; }
    public Money balance()   { return balance; }
    public Money held()      { return held; }
    public Money available() { return balance.subtract(held); }

    public void hold(Money m)    { if (available().isLessThan(m)) throw new IllegalStateException("Yetersiz bakiye"); held = held.add(m); }
    public void release(Money m) { held = held.subtract(m); }
    public void withdraw(Money m){ held = held.subtract(m); balance = balance.subtract(m); }
    public void deposit(Money m) { balance = balance.add(m); }
}
