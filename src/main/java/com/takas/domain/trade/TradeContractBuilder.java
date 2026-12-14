package com.takas.domain.trade;

import com.takas.domain.model.Item;
import com.takas.domain.model.Money;
import com.takas.domain.model.User;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Builder kalıbı – <<Builder>> (Görev 1 – Recep)
 * build() doğrulamaları → InvalidContractException:
 *  • boş takas: hiç eşya ve bakiye yok
 *  • kendine takas: proposer == counterparty
 * Eşya sahipliği burada kontrol EDİLMEZ (TradeCoordinator, InventoryPort ile build()'den önce yapar).
 */
public class TradeContractBuilder {
    private User proposer;
    private User counterparty;
    private final List<Item> offeredItems = new ArrayList<>();
    private final List<Item> requestedItems = new ArrayList<>();
    private Money balance;
    private CommissionRule commissionRule;
    private final List<Condition> conditions = new ArrayList<>();

    public TradeContractBuilder proposer(User user)              { this.proposer = user; return this; }
    public TradeContractBuilder counterparty(User user)          { this.counterparty = user; return this; }
    public TradeContractBuilder offerItem(Item item)             { this.offeredItems.add(item); return this; }
    public TradeContractBuilder requestItem(Item item)           { this.requestedItems.add(item); return this; }
    public TradeContractBuilder balance(Money money)             { this.balance = money; return this; }
    public TradeContractBuilder commissionRule(CommissionRule r) { this.commissionRule = r; return this; }
    public TradeContractBuilder condition(Condition c)           { this.conditions.add(c); return this; }

    public TradeContract build() {
        if (proposer == null || counterparty == null) {
            throw new InvalidContractException("Teklif eden ve karşı taraf belirtilmeli");
        }
        if (proposer.id().equals(counterparty.id())) {
            throw new InvalidContractException("Kullanıcı kendisiyle takas yapamaz");
        }
        boolean noItems = offeredItems.isEmpty() && requestedItems.isEmpty();
        boolean noBalance = balance == null || balance.amount().signum() == 0;
        if (noItems && noBalance) {
            throw new InvalidContractException("Boş takas: hiç eşya ve bakiye yok");
        }

        // Bakiye verilmediyse eşyaların para biriminde 0 kabul edilir (null taşınmaz).
        Money finalBalance = balance != null ? balance : new Money(BigDecimal.ZERO, firstItemCurrency());
        // Komisyon kuralı verilmediyse komisyon yok (%0).
        CommissionRule finalRule = commissionRule != null ? commissionRule : new PercentageCommission(BigDecimal.ZERO);

        return new TradeContract(proposer, counterparty, offeredItems, requestedItems,
                finalBalance, finalRule, conditions);
    }

    private String firstItemCurrency() {
        return (offeredItems.isEmpty() ? requestedItems : offeredItems).get(0).marketValue().currency();
    }
}
