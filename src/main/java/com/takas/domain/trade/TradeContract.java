package com.takas.domain.trade;

import com.takas.domain.model.Item;
import com.takas.domain.model.Money;
import com.takas.domain.model.User;
import java.util.List;

/**
 * Builder kalıbı – <<Product>> (Görev 1 – Recep)
 * TODO (Recep): TradeContractBuilder, CommissionRule ve Condition eklenecek; constructor builder'a taşınacak.
 */
public class TradeContract {
    private final User proposer;
    private final User counterparty;
    private final List<Item> offeredItems;
    private final List<Item> requestedItems;
    private final Money balance;

    TradeContract(User proposer, User counterparty, List<Item> offeredItems, List<Item> requestedItems, Money balance) {
        this.proposer = proposer;
        this.counterparty = counterparty;
        this.offeredItems = List.copyOf(offeredItems);
        this.requestedItems = List.copyOf(requestedItems);
        this.balance = balance;
    }

    public User proposer()            { return proposer; }
    public User counterparty()        { return counterparty; }
    public List<Item> offeredItems()  { return offeredItems; }
    public List<Item> requestedItems(){ return requestedItems; }
    public Money balance()            { return balance; }
}
