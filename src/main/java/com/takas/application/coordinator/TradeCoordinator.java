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
import com.takas.domain.trade.CommissionRule;
import com.takas.domain.trade.Condition;
import com.takas.domain.trade.IllegalTransitionException;
import com.takas.domain.trade.InvalidContractException;
import com.takas.domain.trade.TradeContract;
import com.takas.domain.trade.TradeContractBuilder;
import com.takas.domain.trade.TradeOffer;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Mediator kalıbı – <<Mediator>> (Görev 2 – Furkan)
 * İş kuralı içermez; port ve TradeOffer çağrılarının sırasını koordine eder.
 */
public class TradeCoordinator {
    /** Komisyonun yattığı hesap. Komisyonlu takas için bu kullanıcının da cüzdanı kayıtlı olmalı. */
    public static final User PLATFORM = new User("platform", "Platform", 100);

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
        return createTrade(proposer, counterparty, offeredItems, requestedItems, balance, null, List.of());
    }

    /** Komisyon kuralı ve şartlarıyla birlikte teklif oluşturur. */
    public TradeOffer createTrade(User proposer, User counterparty, List<Item> offeredItems,
                                  List<Item> requestedItems, Money balance,
                                  CommissionRule commissionRule, List<Condition> conditions) {
        requireOwnership(proposer, offeredItems, counterparty, requestedItems);

        TradeContractBuilder builder = new TradeContractBuilder()
                .proposer(proposer)
                .counterparty(counterparty)
                .balance(balance)
                .commissionRule(commissionRule);
        offeredItems.forEach(builder::offerItem);
        requestedItems.forEach(builder::requestItem);
        conditions.forEach(builder::condition);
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
        Money commission = contract.commission();
        Money total = balance.add(commission);   // teklif edenden çıkacak toplam

        // 0. Sahiplik ve şart kontrolü (şartın kuralını sözleşme bilir, burada sadece sorulur)
        try {
            if (!ownsAll(proposer, offeredItems) || !ownsAll(counterparty, requestedItems)) {
                offer.reject();
                repository.save(offer);
                events.publish(new TradeCancelled(offer, "eşya artık sahibinde değil", Instant.now()));
                return;
            }
            if (rejectIfConditionUnmet(offer)) return;
        } catch (IllegalTransitionException e) {
            // Teklif zaten bitmiş: kullanıcı kabul etmek istedi, hata da bunu söylesin
            throw new IllegalTransitionException(offer.state(), "accept");
        }

        // 1-2. Kabul, kilit ve bloke
        offer.accept();
        inventory.lockItems(proposer, offeredItems);
        inventory.lockItems(counterparty, requestedItems);
        try {
            wallet.hold(proposer, total);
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
            if (commission.amount().signum() > 0) wallet.transfer(proposer, PLATFORM, commission);
            offer.complete();
            repository.save(offer);
            events.publish(new TradeCompleted(offer, Instant.now()));
        } else {
            inventory.unlockItems(proposer, offeredItems);
            inventory.unlockItems(counterparty, requestedItems);
            wallet.release(proposer, total);
            offer.cancel();
            repository.save(offer);
            events.publish(new TradeCancelled(offer, "güvenlik reddi", Instant.now()));
        }
    }

    /** Süresi dolan teklifi kapatır; şartları hâlâ sağlanıyorsa bir şey yapmaz. */
    public void expireTrade(String offerId) {
        rejectIfConditionUnmet(find(offerId));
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

    private boolean rejectIfConditionUnmet(TradeOffer offer) {
        Optional<Condition> unmet = offer.contract().unmetCondition();
        if (unmet.isEmpty()) return false;
        offer.reject();
        repository.save(offer);
        events.publish(new TradeCancelled(offer, unmet.get().failureReason(), Instant.now()));
        return true;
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
