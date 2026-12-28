package com.takas.domain.trade;

import com.takas.domain.model.Item;
import com.takas.domain.model.Money;
import com.takas.domain.model.User;
import java.util.List;
import java.util.Optional;

/**
 * Builder kalıbı – <<Product>> (Görev 1 – Recep)
 * Sadece TradeContractBuilder.build() ile oluşturulur (constructor package-private).
 */
public class TradeContract {
    private final User proposer;
    private final User counterparty;
    private final List<Item> offeredItems;
    private final List<Item> requestedItems;
    private final Money balance;
    private final CommissionRule commissionRule;
    private final List<Condition> conditions;

    TradeContract(User proposer, User counterparty, List<Item> offeredItems, List<Item> requestedItems,
                  Money balance, CommissionRule commissionRule, List<Condition> conditions) {
        this.proposer = proposer;
        this.counterparty = counterparty;
        this.offeredItems = List.copyOf(offeredItems);
        this.requestedItems = List.copyOf(requestedItems);
        this.balance = balance;
        this.commissionRule = commissionRule;
        this.conditions = List.copyOf(conditions);
    }

    public User proposer()                { return proposer; }
    public User counterparty()            { return counterparty; }
    public List<Item> offeredItems()      { return offeredItems; }
    public List<Item> requestedItems()    { return requestedItems; }
    public Money balance()                { return balance; }
    public CommissionRule commissionRule(){ return commissionRule; }
    public List<Condition> conditions()   { return conditions; }

    /** Teklif edenin ödeyeceği komisyon; tutarı seçilen CommissionRule hesaplar. */
    public Money commission()             { return commissionRule.calculate(this); }

    /** Sağlanmayan ilk şart; hepsi sağlanıyorsa boş. */
    public Optional<Condition> unmetCondition() {
        return conditions.stream().filter(c -> !c.isSatisfiedBy(this)).findFirst();
    }
}
