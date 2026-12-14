package com.takas.application.coordinator;

import com.takas.application.port.EventPublisher;
import com.takas.application.port.InventoryPort;
import com.takas.application.port.SecurityPort;
import com.takas.application.port.TradeRepository;
import com.takas.application.port.WalletPort;
import com.takas.domain.event.ItemListed;
import com.takas.domain.event.TradeCancelled;
import com.takas.domain.event.TradeCompleted;
import com.takas.domain.event.TradeOffered;
import com.takas.domain.model.Item;
import com.takas.domain.model.Money;
import com.takas.domain.model.User;
import com.takas.domain.trade.InvalidContractException;
import com.takas.domain.trade.TradeContract;
import com.takas.domain.trade.TradeContractBuilder;
import com.takas.domain.trade.TradeOffer;
import java.time.Instant;
import java.util.List;

/**
 * Mediator kalıbı – <<Mediator>> (Görev 2 – Furkan)
 * İş kuralı içermez; port ve TradeOffer çağrılarının sırasını koordine eder.
 */
public class TradeCoordinator {
    private final InventoryPort inventory;
    private final WalletPort wallet;
    private final SecurityPort security;
    private final TradeRepository repository;
    private final EventPublisher events;

    public TradeCoordinator(InventoryPort inventory, WalletPort wallet, SecurityPort security,
                            TradeRepository repository, EventPublisher events) {
        this.inventory = inventory;
        this.wallet = wallet;
        this.security = security;
        this.repository = repository;
        this.events = events;
    }

    public TradeOffer createTrade(User proposer, User counterparty, List<Item> offeredItems,
                                  List<Item> requestedItems, Money balance) {
        requireOwnership(proposer, offeredItems, counterparty, requestedItems);

        TradeContractBuilder builder = new TradeContractBuilder()
                .proposer(proposer)
                .counterparty(counterparty)
                .balance(balance);
        offeredItems.forEach(builder::offerItem);
        requestedItems.forEach(builder::requestItem);
        TradeContract contract = builder.build();

        TradeOffer offer = new TradeOffer(contract);
        offer.submit();
        repository.save(offer);

        events.publish(new TradeOffered(offer, Instant.now()));
        for (Item item : offeredItems) {
            events.publish(new ItemListed(item, proposer, Instant.now()));
        }
        return offer;
    }

    public void counterTrade(String offerId, List<Item> offeredItems, List<Item> requestedItems, Money balance) {
        TradeOffer offer = find(offerId);
        TradeContract old = offer.contract();
        requireOwnership(old.proposer(), offeredItems, old.counterparty(), requestedItems);

        TradeContractBuilder builder = new TradeContractBuilder()
                .proposer(old.proposer())
                .counterparty(old.counterparty())
                .balance(balance)
                .commissionRule(old.commissionRule());
        offeredItems.forEach(builder::offerItem);
        requestedItems.forEach(builder::requestItem);
        old.conditions().forEach(builder::condition);

        offer.counter(builder.build());
        repository.save(offer);
        events.publish(new TradeOffered(offer, Instant.now()));
    }

    public void acceptTrade(String offerId) {
        TradeOffer offer = find(offerId);
        TradeContract contract = offer.contract();
        User proposer = contract.proposer();
        User counterparty = contract.counterparty();
        List<Item> offeredItems = contract.offeredItems();
        List<Item> requestedItems = contract.requestedItems();
        Money balance = contract.balance();

        // 0. Sahiplik kontrolü
        if (!ownsAll(proposer, offeredItems) || !ownsAll(counterparty, requestedItems)) {
            offer.reject();
            repository.save(offer);
            events.publish(new TradeCancelled(offer, "eşya artık sahibinde değil", Instant.now()));
            return;
        }

        // 1-2. Kabul, kilit ve bloke
        offer.accept();
        inventory.lockItems(proposer, offeredItems);
        inventory.lockItems(counterparty, requestedItems);
        try {
            wallet.hold(proposer, balance);
        } catch (IllegalStateException e) {
            // Telafi: bloke başarısız, hold yapılmadığı için release gerekmez
            inventory.unlockItems(proposer, offeredItems);
            inventory.unlockItems(counterparty, requestedItems);
            offer.cancel();
            repository.save(offer);
            events.publish(new TradeCancelled(offer, "yetersiz bakiye", Instant.now()));
            return;
        }

        // 3. Güvenlik kontrolü (iki taraf da sorgulanır)
        boolean proposerOk = security.verify(proposer, offer);
        boolean counterpartyOk = security.verify(counterparty, offer);

        if (proposerOk && counterpartyOk) {
            inventory.transferItems(proposer, counterparty, offeredItems);
            inventory.transferItems(counterparty, proposer, requestedItems);
            wallet.transfer(proposer, counterparty, balance);
            offer.complete();
            repository.save(offer);
            events.publish(new TradeCompleted(offer, Instant.now()));
        } else {
            inventory.unlockItems(proposer, offeredItems);
            inventory.unlockItems(counterparty, requestedItems);
            wallet.release(proposer, balance);
            offer.cancel();
            repository.save(offer);
            events.publish(new TradeCancelled(offer, "güvenlik reddi", Instant.now()));
        }
    }

    public void rejectTrade(String offerId) {
        TradeOffer offer = find(offerId);
        offer.reject();
        repository.save(offer);
        events.publish(new TradeCancelled(offer, "reddedildi", Instant.now()));
    }

    public void cancelTrade(String offerId) {
        TradeOffer offer = find(offerId);
        offer.cancel();
        repository.save(offer);
        events.publish(new TradeCancelled(offer, "iptal edildi", Instant.now()));
    }

    private TradeOffer find(String offerId) {
        return repository.findById(offerId)
                .orElseThrow(() -> new IllegalArgumentException("Teklif bulunamadı: " + offerId));
    }

    private void requireOwnership(User proposer, List<Item> offeredItems, User counterparty, List<Item> requestedItems) {
        if (!ownsAll(proposer, offeredItems) || !ownsAll(counterparty, requestedItems)) {
            throw new InvalidContractException("eşya sahibinde değil");
        }
    }

    private boolean ownsAll(User user, List<Item> items) {
        for (Item item : items) {
            if (!inventory.owns(user, item)) return false;
        }
        return true;
    }
}
