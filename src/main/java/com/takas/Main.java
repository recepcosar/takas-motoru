package com.takas;

import com.takas.adapter.notification.EmailNotifier;
import com.takas.adapter.notification.InAppNotifier;
import com.takas.adapter.notification.WebSocketNotifier;
import com.takas.adapter.persistence.InMemoryInventoryAdapter;
import com.takas.adapter.persistence.InMemoryTradeRepository;
import com.takas.adapter.persistence.InMemoryWalletAdapter;
import com.takas.adapter.security.FakeSecurityAdapter;
import com.takas.application.coordinator.TradeCoordinator;
import com.takas.application.matching.MatchCriteria;
import com.takas.application.matching.MatchScore;
import com.takas.application.matching.MatchmakingService;
import com.takas.application.matching.PriceProximityScorer;
import com.takas.application.matching.RarityScorer;
import com.takas.application.matching.ReputationScorer;
import com.takas.application.notification.InMemoryEventPublisher;
import com.takas.application.notification.PriceTracker;
import com.takas.application.notification.Watchlist;
import com.takas.domain.event.ItemListed;
import com.takas.domain.event.PriceDropped;
import com.takas.domain.event.TradeCancelled;
import com.takas.domain.event.TradeCompleted;
import com.takas.domain.event.TradeOffered;
import com.takas.domain.model.Inventory;
import com.takas.domain.model.Item;
import com.takas.domain.model.Money;
import com.takas.domain.model.Rarity;
import com.takas.domain.model.User;
import com.takas.domain.model.Wallet;
import com.takas.domain.trade.IllegalTransitionException;
import com.takas.domain.trade.InvalidContractException;
import com.takas.domain.trade.TradeOffer;
import java.io.FileOutputStream;
import java.io.FileDescriptor;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;

/**
 * <<composition root>> – Nesneleri oluşturur, birbirine bağlar ve uçtan uca demo senaryosunu çalıştırır.
 * (Görev 2 – Furkan, entegrasyon)
 *
 * Windows terminalinde Türkçe karakterler bozuk görünürse önce: chcp 65001
 */
public class Main {

    // ----- Demo verisi -----
    static final User ALI  = new User("u1", "Ali", 80);
    static final User AYSE = new User("u2", "Ayşe", 60);
    static final User VELI = new User("u3", "Veli", 90);

    static final Item KILIC  = new Item("i1", "Kılıç", Rarity.EPIC, Money.of(100, "TRY"));
    static final Item KALKAN = new Item("i2", "Kalkan", Rarity.RARE, Money.of(60, "TRY"));
    static final Item ASA    = new Item("i3", "Asa", Rarity.LEGENDARY, Money.of(150, "TRY"));
    static final Item YAY    = new Item("i4", "Yay", Rarity.COMMON, Money.of(20, "TRY"));

    static final Inventory ALI_INV  = new Inventory(ALI);
    static final Inventory AYSE_INV = new Inventory(AYSE);
    static final Inventory VELI_INV = new Inventory(VELI);
    static final Wallet ALI_WALLET  = new Wallet(ALI, Money.of(100, "TRY"));
    static final Wallet AYSE_WALLET = new Wallet(AYSE, Money.of(100, "TRY"));
    static final Wallet VELI_WALLET = new Wallet(VELI, Money.of(100, "TRY"));

    public static void main(String[] args) {
        System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8));

        // ===== Kurulum (Hexagonal: adapter'lar port'lara takılır) =====
        ALI_INV.add(KILIC);
        AYSE_INV.add(KALKAN);
        VELI_INV.add(ASA);
        VELI_INV.add(YAY);

        InMemoryInventoryAdapter inventory = new InMemoryInventoryAdapter();
        inventory.register(ALI_INV);
        inventory.register(AYSE_INV);
        inventory.register(VELI_INV);

        InMemoryWalletAdapter wallets = new InMemoryWalletAdapter();
        wallets.register(ALI_WALLET);
        wallets.register(AYSE_WALLET);
        wallets.register(VELI_WALLET);

        FakeSecurityAdapter security = new FakeSecurityAdapter();
        InMemoryTradeRepository repository = new InMemoryTradeRepository();
        InMemoryEventPublisher events = new InMemoryEventPublisher();

        // Observer: bildiriciler istedikleri olaylara abone olur
        Watchlist watchlist = new Watchlist();
        EmailNotifier email = new EmailNotifier(watchlist);
        WebSocketNotifier webSocket = new WebSocketNotifier(watchlist);
        InAppNotifier inApp = new InAppNotifier(watchlist);
        events.subscribe(PriceDropped.class, email);
        events.subscribe(PriceDropped.class, webSocket);
        events.subscribe(PriceDropped.class, inApp);
        events.subscribe(ItemListed.class, webSocket);
        events.subscribe(TradeOffered.class, inApp);
        events.subscribe(TradeCompleted.class, email);
        events.subscribe(TradeCompleted.class, inApp);
        events.subscribe(TradeCancelled.class, inApp);

        // Mediator: tüm port'ları tanıyan tek nesne
        TradeCoordinator coordinator = new TradeCoordinator(inventory, wallets, security, repository, events);

        watchlist.add(VELI, KILIC);   // Veli Kılıç'ı izliyor
        watchlist.add(AYSE, ASA);     // Ayşe Asa'yı izliyor

        durum("Başlangıç");

        // ===== 1. Takas: teklif → karşı teklif → kabul (State + Builder + Mediator) =====
        baslik("1. Ali, Kılıç'ı Ayşe'nin Kalkan'ına teklif ediyor");
        TradeOffer offer = coordinator.createTrade(ALI, AYSE, List.of(KILIC), List.of(KALKAN), null);
        System.out.println("  Durum: " + offer.stateName());

        baslik("2. Ayşe karşı teklif veriyor: Kalkan'ın yanına Ali 20 TRY eklesin");
        coordinator.counterTrade(offer.id(), List.of(KILIC), List.of(KALKAN), Money.of(20, "TRY"));
        System.out.println("  Durum: " + offer.stateName());

        baslik("3. Ayşe kabul ediyor → sahiplik, kilit, bloke, güvenlik, transfer");
        coordinator.acceptTrade(offer.id());
        System.out.println("  Durum: " + offer.stateName());
        durum("Takas sonrası");

        baslik("4. Tamamlanmış takası iptal etmeyi deniyoruz (State kalıbı izin vermez)");
        try {
            coordinator.cancelTrade(offer.id());
        } catch (IllegalTransitionException e) {
            System.out.println("  Hata: " + e.getMessage());
        }

        // ===== 2. Güvenlik reddi: Mediator telafi eder =====
        baslik("5. Veli şüpheli işaretli. Yay'ını Ali'nin Kalkan'ına teklif ediyor, Ali kabul ediyor");
        security.markSuspicious(VELI);
        TradeOffer suspicious = coordinator.createTrade(VELI, ALI, List.of(YAY), List.of(KALKAN), null);
        coordinator.acceptTrade(suspicious.id());
        System.out.println("  Durum: " + suspicious.stateName() + " (eşyalar yerinde, kilitler açık)");

        baslik("6. Sahip olmadığı eşyayı teklif etmek");
        try {
            coordinator.createTrade(ALI, VELI, List.of(ASA), List.of(YAY), null);
        } catch (InvalidContractException e) {
            System.out.println("  Hata: " + e.getMessage());
        }

        // ===== 3. Fiyat izleme (Observer) =====
        baslik("7. Kılıç'ın fiyatı 100 → 80 TRY (izleyen: Veli)");
        PriceTracker priceTracker = new PriceTracker(events);
        priceTracker.updatePrice(KILIC, Money.of(80, "TRY"));

        baslik("8. Kılıç'ın fiyatı 80 → 90 TRY (fiyat artışı, bildirim yok)");
        priceTracker.updatePrice(KILIC, Money.of(90, "TRY"));
        System.out.println("  (bildirim gönderilmedi)");

        // ===== 4. Eşleştirme (Strategy) =====
        baslik("9. Açık teklifler oluşturuluyor");
        TradeOffer o1 = coordinator.createTrade(AYSE, ALI, List.of(KILIC), List.of(KALKAN), null);
        TradeOffer o2 = coordinator.createTrade(VELI, AYSE, List.of(ASA), List.of(), null);
        TradeOffer o3 = coordinator.createTrade(ALI, VELI, List.of(KALKAN), List.of(YAY), null);

        baslik("10. Eşleşme önerisi: en az EPIC, 50–120 TRY arası");
        MatchmakingService matchmaking = new MatchmakingService(
                List.of(new RarityScorer(), new PriceProximityScorer(), new ReputationScorer()), 0.6);
        MatchCriteria criteria = new MatchCriteria(Rarity.EPIC, Money.of(50, "TRY"), Money.of(120, "TRY"));
        List<MatchScore> suggestions = matchmaking.suggest(criteria, List.of(o1, o2, o3), 3);
        int i = 1;
        for (MatchScore s : suggestions) {
            System.out.printf("  %d) %s teklif ediyor: %s  → puan %.2f%n", i++,
                    s.offer().contract().proposer().username(), esyalar(s.offer().contract().offeredItems()), s.score());
        }
        System.out.println("  (eşik 0.60: " + (3 - suggestions.size()) + " teklif elendi)");

        System.out.println("\nDemo bitti.");
    }

    // ----- Yardımcılar -----
    private static void baslik(String text) {
        System.out.println("\n=== " + text + " ===");
    }

    private static void durum(String text) {
        baslik(text);
        for (Inventory inv : List.of(ALI_INV, AYSE_INV, VELI_INV)) {
            Wallet w = inv == ALI_INV ? ALI_WALLET : inv == AYSE_INV ? AYSE_WALLET : VELI_WALLET;
            System.out.printf("  %-5s envanter: %-14s bakiye: %s TRY%n",
                    inv.owner().username(), esyalar(List.copyOf(inv.items())),
                    w.balance().amount().stripTrailingZeros().toPlainString());
        }
    }

    private static String esyalar(List<Item> items) {
        return items.isEmpty() ? "-" : items.stream().map(Item::name).collect(Collectors.joining(", "));
    }
}
