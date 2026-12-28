package com.takas.adapter.ui;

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
import com.takas.domain.trade.CommissionRule;
import com.takas.domain.trade.Condition;
import com.takas.domain.trade.CounterOfferedState;
import com.takas.domain.trade.ExpiryCondition;
import com.takas.domain.trade.FixedCommission;
import com.takas.domain.trade.IllegalTransitionException;
import com.takas.domain.trade.InvalidContractException;
import com.takas.domain.trade.MinRarityCondition;
import com.takas.domain.trade.OfferedState;
import com.takas.domain.trade.PercentageCommission;
import com.takas.domain.trade.TradeContract;
import com.takas.domain.trade.TradeContractBuilder;
import com.takas.domain.trade.TradeOffer;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.awt.GraphicsEnvironment;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import javax.swing.Box;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.DefaultListSelectionModel;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextPane;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import javax.swing.border.AbstractBorder;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.border.MatteBorder;
import javax.swing.plaf.BorderUIResource;
import javax.swing.plaf.ColorUIResource;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.FontUIResource;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.plaf.basic.BasicSpinnerUI;
import javax.swing.plaf.metal.DefaultMetalTheme;
import javax.swing.plaf.metal.MetalLookAndFeel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/**
 * <<composition root>> – Swing masaüstü arayüzü (Furkan, arayüz).
 * Kurulum Main ile aynıdır. Arayüz iş kuralı içermez: sadece TradeCoordinator,
 * PriceTracker, Watchlist ve MatchmakingService'i çağırır, sonucu gösterir.
 * Görünüm sadece JDK ile yapılır (Metal üzerine düz tema + özel çizilen bileşenler), dış kütüphane yok.
 */
public class TakasApp {
    private static final String TRY = "TRY";
    private static final double MATCH_THRESHOLD = 0.6;

    // ----- Demo verisi (Main ile aynı) -----
    private final User ali  = new User("u1", "Ali", 80);
    private final User ayse = new User("u2", "Ayşe", 60);
    private final User veli = new User("u3", "Veli", 90);
    private final List<User> users = List.of(ali, ayse, veli);

    private final Item kilic  = new Item("i1", "Kılıç", Rarity.EPIC, Money.of(100, TRY));
    private final Item kalkan = new Item("i2", "Kalkan", Rarity.RARE, Money.of(60, TRY));
    private final Item asa    = new Item("i3", "Asa", Rarity.LEGENDARY, Money.of(150, TRY));
    private final Item yay    = new Item("i4", "Yay", Rarity.COMMON, Money.of(20, TRY));
    private final List<Item> allItems = List.of(kilic, kalkan, asa, yay);

    private final Map<User, Inventory> inventories = new LinkedHashMap<>();
    private final Map<User, Wallet> wallets = new LinkedHashMap<>();
    private final Wallet platformWallet = new Wallet(TradeCoordinator.PLATFORM, Money.of(0, TRY));   // komisyonlar buraya yatar

    // ----- Çekirdek -----
    private final InMemoryEventPublisher events = new InMemoryEventPublisher();
    private final Watchlist watchlist = new Watchlist();
    private final FakeSecurityAdapter security = new FakeSecurityAdapter();
    private final TradeCoordinator coordinator;
    private final PriceTracker priceTracker = new PriceTracker(events);
    private final MatchmakingService matchmaking = new MatchmakingService(
            List.of(new RarityScorer(), new PriceProximityScorer(), new ReputationScorer()), MATCH_THRESHOLD);

    // ----- Arayüz durumu -----
    private final List<TradeOffer> offers = new ArrayList<>();      // TradeRepository'de findAll yok; arayüz kendi tutar
    private final Map<Item, Money> lastPrices = new LinkedHashMap<>();
    private final Set<User> suspicious = new LinkedHashSet<>();    // FakeSecurityAdapter sorgu metodu sunmuyor; arayüz kendi tutar
    private final Set<String> countered = new LinkedHashSet<>();   // karşı teklif görmüş takasların kimliği (akış çizimi için)
    private final Map<String, String> cancelReasons = new LinkedHashMap<>();
    private final JTextPane notifications = new JTextPane();

    private Runnable matchRefresh = () -> { };                     // son Öner aramasını tazeler

    private JFrame frame;
    private final CardLayout pages = new CardLayout();
    private final JPanel pageHost = new JPanel(pages);
    private final List<NavButton> nav = new ArrayList<>();
    private final ThemedLabel pageTitle = new ThemedLabel(" ", Font.BOLD, 24, false);
    private final ThemedLabel pageSubtitle = new ThemedLabel(" ", Font.PLAIN, 13, true);
    private NavButton themeButton;
    private final JPanel userCards = new JPanel(new GridLayout(1, 3, 16, 16));
    private final StatTile openTile = new StatTile("Açık teklif", "Teklif Edildi");
    private final StatTile doneTile = new StatTile("Tamamlanan", "Tamamlandı");
    private final StatTile cancelledTile = new StatTile("İptal edilen", "İptal Edildi");
    private final StatTile watchTile = new StatTile("İzlenen eşya", "Karşı Teklif");
    private final StatTile incomeTile = new StatTile("TRY komisyon", "Tamamlandı");
    private final FlowView lastFlow = new FlowView();       // Genel Bakış: son teklif
    private final FlowView selectedFlow = new FlowView();   // Teklifler: seçili teklif
    private final ThemedLabel selectedTerms = new ThemedLabel(" ", Font.PLAIN, 13, false);   // komisyon, süre, nadirlik
    private final DefaultTableModel offerModel = table("No", "ID", "Teklif Eden", "Verilen", "Karşı Taraf", "İstenen", "Bakiye", "DURUM");
    private final DefaultTableModel priceModel = table("Eşya", "Nadirlik", "Piyasa Değeri", "Son Fiyat", "İzleyenler");
    private final DefaultTableModel matchModel = table("Sıra", "ID", "Teklif Eden", "Verilen", "İstenen", "DURUM", "Puan");
    private final JTable offerTable = styledTable(offerModel);
    private final JTable priceTable = styledTable(priceModel);
    private final JTable matchTable = styledTable(matchModel);
    private final JComboBox<User> proposerBox = new JComboBox<>(users.toArray(new User[0]));
    private final JComboBox<User> counterpartyBox = new JComboBox<>(users.toArray(new User[0]));
    private final DefaultListModel<Item> offeredModel = new DefaultListModel<>();
    private final DefaultListModel<Item> requestedModel = new DefaultListModel<>();

    public TakasApp() {
        // ===== Kurulum (Hexagonal: adapter'lar port'lara takılır) =====
        for (User u : users) {
            inventories.put(u, new Inventory(u));
            wallets.put(u, new Wallet(u, Money.of(100, TRY)));
        }
        inventories.get(ali).add(kilic);
        inventories.get(ayse).add(kalkan);
        inventories.get(veli).add(asa);
        inventories.get(veli).add(yay);

        InMemoryInventoryAdapter inventoryAdapter = new InMemoryInventoryAdapter();
        inventories.values().forEach(inventoryAdapter::register);
        InMemoryWalletAdapter walletAdapter = new InMemoryWalletAdapter();
        wallets.values().forEach(walletAdapter::register);
        walletAdapter.register(platformWallet);

        // Bildiricilerin System.out çıktısı Bildirimler paneline akar
        System.setOut(new PrintStream(new LogOutputStream(notifications), true, StandardCharsets.UTF_8));

        // Observer: GuiNotifier önce abone olur ki olay başlığı, alıcı satırlarından önce yazılsın
        GuiNotifier gui = new GuiNotifier(notifications);
        events.subscribe(TradeOffered.class, gui);
        events.subscribe(TradeCompleted.class, gui);
        events.subscribe(TradeCancelled.class, gui);
        events.subscribe(ItemListed.class, gui);
        events.subscribe(PriceDropped.class, gui);

        // Akış çiziminde iptal nedenini göstermek için
        events.subscribe(TradeCancelled.class,
                e -> cancelReasons.put(((TradeCancelled) e).offer().id(), ((TradeCancelled) e).reason()));

        // Konsol bildiricileri Main'deki gibi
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
        coordinator = new TradeCoordinator(inventoryAdapter, walletAdapter, security,
                new InMemoryTradeRepository(), events);

        watchlist.add(veli, kilic);
        watchlist.add(ayse, asa);
        markSuspicious(veli);   // Main'deki gibi: güvenlik reddi senaryosu için
    }

    private void markSuspicious(User user) {
        security.markSuspicious(user);
        suspicious.add(user);
    }

    private void clearSuspicious(User user) {
        security.clearSuspicious(user);
        suspicious.remove(user);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            installTheme(LIGHT);   // bileşenler oluşturulmadan önce
            new TakasApp().show();
        });
    }

    private static final String[][] PAGES = {
        {"Genel Bakış", "Kullanıcılar, eşyaları ve cüzdanları"},
        {"Teklif Oluştur", "Eşyaların üstüne tıklayarak seçin"},
        {"Teklifler", "Bir teklif seçip işlem yapın"},
        {"Fiyat & İzleme", "Fiyat düşünce eşyayı izleyenlere bildirim gider"},
        {"Eşleşme", "Açık teklifler nadirlik, fiyat yakınlığı ve itibara göre puanlanır"},
    };

    private void show() {
        frame = new JFrame("Takas Motoru");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        JComponent[] contents = {overviewPage(), createOfferTab(), offersTab(), priceTab(), matchTab()};
        for (int i = 0; i < contents.length; i++) pageHost.add(contents[i], String.valueOf(i));

        JPanel titles = clear(new JPanel(new GridLayout(2, 1, 0, 2)));
        titles.setBorder(new EmptyBorder(20, 20, 4, 20));
        titles.add(pageTitle);
        titles.add(pageSubtitle);
        JPanel main = new JPanel(new BorderLayout());
        main.add(titles, BorderLayout.NORTH);
        main.add(pageHost, BorderLayout.CENTER);
        main.setMinimumSize(new Dimension(620, 0));

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, main, notificationSection());
        split.setResizeWeight(0.85);
        split.setContinuousLayout(true);

        frame.add(sidebar(), BorderLayout.WEST);
        frame.add(split, BorderLayout.CENTER);

        showPage(0);
        refreshAll();
        frame.setSize(new Dimension(1440, 860));
        frame.setMinimumSize(new Dimension(1100, 640));
        frame.setExtendedState(JFrame.MAXIMIZED_BOTH);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        new Timer(1000, e -> tick()).start();
    }

    /** Her saniye: geri sayımı günceller, süresi dolan açık teklifi kapattırır. */
    private void tick() {
        List<TradeOffer> expired = offers.stream().filter(o -> isOpen(o) && isExpired(o)).collect(Collectors.toList());
        if (expired.isEmpty()) selectedTerms.setText(termsOf(selectedOffer()));
        else run(() -> expired.forEach(o -> coordinator.expireTrade(o.id())));
    }

    // ===== Yan menü ve tema geçişi =====
    private JComponent sidebar() {
        JPanel side = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = smooth(g);
                g2.setPaint(new GradientPaint(0, 0, SIDE_TOP, 0, getHeight(), SIDE_BOTTOM));
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.dispose();
            }
        };
        side.setBorder(new EmptyBorder(22, 14, 18, 14));
        side.setPreferredSize(new Dimension(SCREEN >= 1450 ? 236 : 190, 0));

        JLabel name = new JLabel("Takas Motoru", new LogoIcon(), SwingConstants.LEFT) {
            @Override public Color getForeground() { return Color.WHITE; }
        };
        name.setFont(font(Font.BOLD, 17));
        name.setIconTextGap(12);
        name.setBorder(new EmptyBorder(0, 6, 26, 0));

        JPanel menu = clear(new JPanel(new GridLayout(0, 1, 0, 6)));
        for (int i = 0; i < PAGES.length; i++) {
            int index = i;
            NavButton b = new NavButton(PAGES[i][0], i);
            b.addActionListener(e -> showPage(index));
            nav.add(b);
            menu.add(b);
        }
        JPanel top = clear(new JPanel(new BorderLayout()));
        top.add(name, BorderLayout.NORTH);
        top.add(menu, BorderLayout.CENTER);

        themeButton = new NavButton("Koyu tema", 5);
        themeButton.addActionListener(e -> toggleTheme());
        side.add(top, BorderLayout.NORTH);
        side.add(themeButton, BorderLayout.SOUTH);
        return side;
    }

    private void showPage(int index) {
        for (int i = 0; i < nav.size(); i++) nav.get(i).active = i == index;
        nav.forEach(Component::repaint);
        pageTitle.setText(PAGES[index][0]);
        pageSubtitle.setText(PAGES[index][1]);
        pages.show(pageHost, String.valueOf(index));
    }

    private void toggleTheme() {
        installTheme(P.dark ? LIGHT : DARK);
        SwingUtilities.updateComponentTreeUI(frame);     // tüm bileşenler yeni temayla anında yeniden kurulur
        for (JTable t : List.of(offerTable, priceTable, matchTable)) applyTableStyle(t);
        themeButton.setText(P.dark ? "Açık tema" : "Koyu tema");
        refreshAll();
        frame.repaint();
    }

    // ===== Bildirimler paneli =====
    private JComponent notificationSection() {
        notifications.setEditable(false);
        notifications.setBackground(LOG_BG);
        notifications.setForeground(GuiNotifier.TEXT);
        notifications.setFont(monoFont(13));
        notifications.setSelectionColor(new Color(0x1E3A5F));
        notifications.setBorder(new EmptyBorder(2, 4, 2, 4));

        JScrollPane scroll = new JScrollPane(notifications);
        scroll.setBorder(new EmptyBorder(0, 0, 0, 0));
        scroll.setBackground(LOG_BG);
        scroll.getViewport().setBackground(LOG_BG);

        Card box = new Card(new BorderLayout());
        box.fill = LOG_BG;
        box.setBorder(new EmptyBorder(10, 12, 10, 6));
        box.add(scroll);

        JPanel section = new JPanel(new BorderLayout(0, 12));
        section.setBorder(new EmptyBorder(20, 6, 20, 20));
        JPanel head = clear(new JPanel(new GridLayout(2, 1, 0, 2)));
        head.add(new ThemedLabel("Bildirimler", Font.BOLD, 16, false));
        head.add(new ThemedLabel("Olaylar, e-posta, WebSocket, uygulama içi", Font.PLAIN, 12, true));
        section.add(head, BorderLayout.NORTH);
        section.add(box, BorderLayout.CENTER);
        section.setMinimumSize(new Dimension(240, 0));
        section.setPreferredSize(new Dimension(Math.max(250, SCREEN / 5), 0));
        return section;
    }

    // ===== 1. Genel Bakış =====
    private JComponent overviewPage() {
        userCards.setOpaque(false);
        ModernButton create = new ModernButton("Teklif oluştur", Kind.PRIMARY);
        create.addActionListener(e -> showPage(1));
        JPanel flow = clear(new JPanel(new BorderLayout(16, 0)));
        flow.add(lastFlow, BorderLayout.CENTER);
        flow.add(centered(create), BorderLayout.EAST);

        JPanel panel = clear(new JPanel(new BorderLayout(0, 16)));
        panel.add(grid(16, openTile, doneTile, cancelledTile, watchTile, incomeTile), BorderLayout.NORTH);
        panel.add(userCards, BorderLayout.CENTER);
        panel.add(card("Son teklifin yolculuğu", null, flow), BorderLayout.SOUTH);
        return page(panel);
    }

    private void refreshOverview() {
        openTile.value(offers.stream().filter(TakasApp::isOpen).count());
        doneTile.value(offers.stream().filter(o -> o.stateName().equals("Tamamlandı")).count());
        cancelledTile.value(offers.stream().filter(o -> o.stateName().equals("İptal Edildi")).count());
        watchTile.value(allItems.stream().filter(i -> !watchlist.watchersOf(i).isEmpty()).count());
        incomeTile.text(platformWallet.balance().amount().stripTrailingZeros().toPlainString());
        show(lastFlow, offers.isEmpty() ? null : offers.get(offers.size() - 1));

        userCards.removeAll();
        for (User u : users) userCards.add(userCard(u));
        userCards.revalidate();
        userCards.repaint();
    }

    private static boolean isOpen(TradeOffer o) {
        return o.state() instanceof OfferedState || o.state() instanceof CounterOfferedState;
    }

    private void show(FlowView view, TradeOffer o) {
        if (o == null) view.show(null, null, false, null);
        else view.show(o.contract().proposer().username() + " ↔ " + o.contract().counterparty().username(),
                o.stateName(), countered.contains(o.id()), cancelReasons.get(o.id()));
    }

    private JComponent userCard(User u) {
        Inventory inv = inventories.get(u);
        Wallet w = wallets.get(u);

        JPanel names = clear(new JPanel(new GridLayout(2, 1, 0, 0)));
        names.add(new ThemedLabel(u.username(), Font.BOLD, 19, false));
        names.add(new ThemedLabel("İtibar " + u.reputation() + "/100", Font.PLAIN, 12, true));
        JPanel head = clear(new JPanel(new BorderLayout(12, 0)));
        head.add(new Avatar(u), BorderLayout.WEST);
        head.add(names, BorderLayout.CENTER);
        boolean flagged = suspicious.contains(u);
        LinkButton mark = new LinkButton(flagged ? "İşareti kaldır" : "Şüpheli yap");
        mark.setToolTipText(flagged ? "Güvenlik servisi bu kullanıcıyı yeniden onaylar"
                : "Güvenlik servisi bu kullanıcının takaslarını reddeder");
        mark.addActionListener(e -> run(() -> {
            if (flagged) clearSuspicious(u); else markSuspicious(u);
        }));
        JPanel status = clear(new JPanel(new GridLayout(0, 1, 0, 2)));
        if (flagged) status.add(new Tag("ŞÜPHELİ", P.danger));
        status.add(mark);
        head.add(centered(status), BorderLayout.EAST);

        JPanel wallet = clear(new JPanel(new GridLayout(1, 2, 8, 0)));
        wallet.add(stat("Bakiye", money(w.available()), 22));
        wallet.add(stat("Bloke", money(w.held()), 22));

        JPanel items = clear(new JPanel(new GridLayout(0, inv.items().size() > 1 ? 2 : 1, 12, 12)));
        for (Item i : inv.items()) items.add(new ItemPanel(i, price(i), inv.isLocked(i)));

        JPanel top = clear(new JPanel(new BorderLayout(0, 18)));
        top.add(head, BorderLayout.NORTH);
        top.add(wallet, BorderLayout.CENTER);
        Card card = new Card(new BorderLayout(0, 18));
        card.add(top, BorderLayout.NORTH);
        card.add(field(inv.items().isEmpty() ? "Eşya yok" : "Eşyalar (" + inv.items().size() + ")", items), BorderLayout.CENTER);
        return card;
    }

    private static JComponent stat(String caption, String value, int size) {
        JPanel p = clear(new JPanel(new GridLayout(2, 1, 0, 2)));
        p.add(new ThemedLabel(caption, Font.PLAIN, 12, true));
        p.add(new ThemedLabel(value, Font.BOLD, size, false));
        return p;
    }

    // ===== 2. Teklif Oluştur =====
    private JComponent createOfferTab() {
        proposerBox.setRenderer(renderer(User::username));
        counterpartyBox.setRenderer(renderer(User::username));
        counterpartyBox.setSelectedItem(ayse);
        proposerBox.addActionListener(e -> refreshCreateLists());
        counterpartyBox.addActionListener(e -> refreshCreateLists());

        JList<Item> offeredList = itemList(offeredModel);
        JList<Item> requestedList = itemList(requestedModel);
        JSpinner balance = moneySpinner(0);

        JComboBox<Commission> commission = new JComboBox<>(Commission.values());
        commission.setRenderer(renderer((Commission c) -> c.label));
        JSpinner commissionValue = new JSpinner(new SpinnerNumberModel(5.0, 0.0, 100.0, 1.0));
        commissionValue.setEnabled(false);
        JComboBox<Integer> expiry = new JComboBox<>(new Integer[]{0, 30, 60, 300});
        expiry.setRenderer(renderer((Integer s) -> s == 0 ? "Süresiz" : duration(s)));
        JComboBox<Rarity> minRarity = new JComboBox<>(Rarity.values());
        minRarity.setRenderer(renderer((Rarity r) -> r == Rarity.COMMON ? "Şart yok" : "En az " + rarityName(r)));
        Supplier<CommissionRule> rule = () -> ((Commission) commission.getSelectedItem())
                .rule(((Number) commissionValue.getValue()).doubleValue());
        Supplier<List<Condition>> rarityOnly = () -> minRarity.getSelectedItem() == Rarity.COMMON ? List.of()
                : List.of(new MinRarityCondition((Rarity) minRarity.getSelectedItem()));

        ModernButton send = new ModernButton("Teklif Gönder", Kind.PRIMARY);
        send.addActionListener(e -> run(() -> {
            List<Condition> conditions = new ArrayList<>();
            int seconds = (Integer) expiry.getSelectedItem();
            if (seconds > 0) conditions.add(new ExpiryCondition(Instant.now().plusSeconds(seconds)));
            conditions.addAll(rarityOnly.get());
            TradeOffer offer = coordinator.createTrade(
                    (User) proposerBox.getSelectedItem(), (User) counterpartyBox.getSelectedItem(),
                    offeredList.getSelectedValuesList(), requestedList.getSelectedValuesList(), money(balance),
                    rule.get(), conditions);
            offers.add(offer);
            offeredList.clearSelection();
            requestedList.clearSelection();
            balance.setValue(0.0);
            commission.setSelectedIndex(0);
            expiry.setSelectedIndex(0);
            minRarity.setSelectedIndex(0);
            showPage(2);
            SwingUtilities.invokeLater(() -> offerTable.setRowSelectionInterval(offers.size() - 1, offers.size() - 1));
        }));

        ThemedLabel summary = new ThemedLabel(" ", Font.BOLD, 14, false);
        ThemedLabel cost = new ThemedLabel(" ", Font.PLAIN, 12, true);
        Runnable update = () -> {
            summary.setText(summaryOf(offeredList, balance) + "   ↔   " + summaryOf(requestedList, null));
            cost.setText(costOf(offeredList.getSelectedValuesList(), requestedList.getSelectedValuesList(),
                    money(balance), rule.get(), rarityOnly.get()));
        };
        offeredList.addListSelectionListener(e -> update.run());
        requestedList.addListSelectionListener(e -> update.run());
        balance.addChangeListener(e -> update.run());
        commission.addActionListener(e -> {
            commissionValue.setEnabled(commission.getSelectedItem() != Commission.NONE);
            update.run();
        });
        commissionValue.addChangeListener(e -> update.run());
        minRarity.addActionListener(e -> update.run());
        update.run();

        Card give = card("Veren taraf", null, side("Teklif eden", proposerBox, "Vereceği eşyalar", offeredList));
        Card take = card("Karşı taraf", null, side("Kullanıcı", counterpartyBox, "İstenen eşyalar", requestedList));
        JPanel bottom = clear(new JPanel(new BorderLayout(16, 0)));
        bottom.add(stacked(summary, cost), BorderLayout.CENTER);
        bottom.add(centered(send), BorderLayout.EAST);
        Card foot = new Card(new BorderLayout(0, 14));
        foot.add(row(field("Eklenecek bakiye (TRY)", balance), field("Komisyon", commission),
                field("Oran / tutar", commissionValue), field("Geçerlilik süresi", expiry),
                field("Nadirlik şartı", minRarity)), BorderLayout.NORTH);
        foot.add(bottom, BorderLayout.CENTER);

        JPanel form = clear(new JPanel(new BorderLayout(0, 16)));
        form.add(grid(16, give, take), BorderLayout.CENTER);
        form.add(foot, BorderLayout.SOUTH);
        return page(form);
    }

    /** Teklif formundaki komisyon seçenekleri; seçim bir CommissionRule (Strategy) nesnesine çevrilir. */
    private enum Commission {
        NONE("Yok"), PERCENT("Yüzde (%)"), FIXED("Sabit (TRY)");

        private final String label;

        Commission(String label) { this.label = label; }

        CommissionRule rule(double value) {
            return switch (this) {
                case NONE -> null;   // TradeContractBuilder bunu %0 kabul eder
                case PERCENT -> new PercentageCommission(BigDecimal.valueOf(value).movePointLeft(2));
                case FIXED -> new FixedCommission(Money.of(value, TRY));
            };
        }
    }

    /** Göndermeden önce: komisyon ne kadar, teklif edenden toplam ne çıkacak, nadirlik şartı tutuyor mu? */
    private String costOf(List<Item> offered, List<Item> requested, Money balance, CommissionRule rule, List<Condition> conditions) {
        User payer = (User) proposerBox.getSelectedItem();
        TradeContractBuilder builder = new TradeContractBuilder().proposer(payer)
                .counterparty((User) counterpartyBox.getSelectedItem()).balance(balance).commissionRule(rule);
        offered.forEach(builder::offerItem);
        requested.forEach(builder::requestItem);
        conditions.forEach(builder::condition);
        TradeContract draft;
        try {
            draft = builder.build();
        } catch (InvalidContractException e) {
            return "Takasa girecek eşyaları seçin";   // henüz geçerli bir sözleşme yok
        }
        String text = rule == null ? "Komisyon yok"
                : "Komisyon " + money(draft.commission()) + " (piyasa değeri ve bakiyeden) · " + payer.username()
                + " toplam " + money(balance.add(draft.commission())) + " öder";
        return draft.unmetCondition().map(c -> "Dikkat: " + c.failureReason() + ", kabul edilince reddedilir").orElse(text);
    }

    private static String duration(long seconds) {
        return seconds < 60 ? seconds + " saniye" : seconds % 60 == 0 ? seconds / 60 + " dakika"
                : seconds / 60 + " dk " + seconds % 60 + " sn";
    }

    private static JComponent side(String who, JComponent box, String what, JList<Item> list) {
        JPanel p = clear(new JPanel(new BorderLayout(0, 16)));
        p.add(field(who, box), BorderLayout.NORTH);
        p.add(field(what, new JScrollPane(list)), BorderLayout.CENTER);
        return p;
    }

    private static String summaryOf(JList<Item> list, JSpinner balance) {
        List<String> parts = list.getSelectedValuesList().stream().map(Item::name).collect(Collectors.toList());
        if (balance != null && ((Number) balance.getValue()).doubleValue() > 0) parts.add(money(money(balance)));
        return parts.isEmpty() ? "seçim yok" : String.join(" + ", parts);
    }

    private void refreshCreateLists() {
        fill(offeredModel, itemsOf((User) proposerBox.getSelectedItem()));
        fill(requestedModel, itemsOf((User) counterpartyBox.getSelectedItem()));
    }

    // ===== 3. Teklifler =====
    private JComponent offersTab() {
        offerTable.getColumnModel().getColumn(7).setCellRenderer(new BadgeRenderer());
        widths(offerTable, 40, 80, 90, 90, 90, 90, 80, 140);

        ModernButton accept = new ModernButton("Kabul Et", Kind.PRIMARY);
        ModernButton counter = new ModernButton("Karşı Teklif", Kind.SECONDARY);
        ModernButton reject = new ModernButton("Reddet", Kind.DANGER);
        ModernButton cancel = new ModernButton("İptal Et", Kind.SECONDARY);
        accept.addActionListener(e -> withSelected(o -> run(() -> coordinator.acceptTrade(o.id()))));
        reject.addActionListener(e -> withSelected(o -> run(() -> coordinator.rejectTrade(o.id()))));
        cancel.addActionListener(e -> withSelected(o -> run(() -> coordinator.cancelTrade(o.id()))));
        counter.addActionListener(e -> withSelected(this::counterOffer));

        offerTable.getSelectionModel().addListSelectionListener(e -> refreshSelectedFlow());

        JPanel flow = clear(new JPanel(new BorderLayout(0, 18)));
        flow.add(selectedFlow, BorderLayout.CENTER);
        JPanel actions = clear(new JPanel(new BorderLayout(0, 14)));
        actions.add(selectedTerms, BorderLayout.NORTH);
        actions.add(row(accept, counter, reject, cancel), BorderLayout.CENTER);
        flow.add(actions, BorderLayout.SOUTH);
        JPanel panel = clear(new JPanel(new BorderLayout(0, 16)));
        panel.add(card("Tüm teklifler", null, tableScroll(offerTable)), BorderLayout.CENTER);
        panel.add(card("Seçili teklifin durumu", "İzin verilmeyen işlemde State kalıbı hata verir.", flow), BorderLayout.SOUTH);
        return page(panel);
    }

    private TradeOffer selectedOffer() {
        int row = offerTable.getSelectedRow();
        return row < 0 || row >= offers.size() ? null : offers.get(row);
    }

    private void refreshSelectedFlow() {
        show(selectedFlow, selectedOffer());
        selectedTerms.setText(termsOf(selectedOffer()));
    }

    private static boolean isExpired(TradeOffer o) {
        return o.contract().conditions().stream()
                .anyMatch(c -> c instanceof ExpiryCondition && !c.isSatisfiedBy(o.contract()));
    }

    /** Seçili teklifin komisyonu ve şartları tek satırda. */
    private static String termsOf(TradeOffer o) {
        if (o == null) return " ";
        TradeContract c = o.contract();
        boolean free = c.commission().amount().signum() == 0;
        if (!isOpen(o)) {
            if (free) return " ";
            return "Komisyon " + money(c.commission()) + (o.stateName().equals("Tamamlandı")
                    ? " " + c.proposer().username() + " hesabından kesildi" : " kesilmedi");
        }
        List<String> parts = new ArrayList<>();
        parts.add(free ? "Komisyon yok" : "Komisyon " + money(c.commission()) + " (" + c.proposer().username() + " öder)");
        for (Condition condition : c.conditions()) {
            if (condition instanceof ExpiryCondition e) {
                long left = Math.max(0, Duration.between(Instant.now(), e.expiresAt()).toSeconds() + 1);
                parts.add("Kalan süre " + duration(left));
            } else if (condition instanceof MinRarityCondition m) {
                parts.add("En az " + rarityName(m.minRarity()) + (m.isSatisfiedBy(c) ? ": uygun" : ": uygun değil"));
            }
        }
        return String.join("   ·   ", parts);
    }

    private void refreshOffers() {
        int selected = offerTable.getSelectedRow();
        offerModel.setRowCount(0);
        int no = 1;
        for (TradeOffer o : offers) {
            TradeContract c = o.contract();
            offerModel.addRow(new Object[]{no++, shortId(o), c.proposer().username(), names(c.offeredItems()),
                    c.counterparty().username(), names(c.requestedItems()), money(c.balance()), o.stateName()});
        }
        if (selected >= 0 && selected < offers.size()) offerTable.setRowSelectionInterval(selected, selected);
        refreshSelectedFlow();
    }

    private void withSelected(Consumer<TradeOffer> action) {
        int row = offerTable.getSelectedRow();
        if (row < 0) {
            info("Önce tablodan bir teklif seçin.", "Teklif seçilmedi");
            return;
        }
        action.accept(offers.get(row));
    }

    private void counterOffer(TradeOffer offer) {
        TradeContract c = offer.contract();
        DefaultListModel<Item> giveModel = new DefaultListModel<>();
        DefaultListModel<Item> wantModel = new DefaultListModel<>();
        fill(giveModel, itemsOf(c.proposer()));
        fill(wantModel, itemsOf(c.counterparty()));
        JList<Item> give = itemList(giveModel);
        JList<Item> want = itemList(wantModel);
        preselect(give, giveModel, c.offeredItems());
        preselect(want, wantModel, c.requestedItems());
        JSpinner balance = moneySpinner(c.balance().amount().doubleValue());

        JPanel panel = clear(new JPanel(new BorderLayout(0, 14)));
        panel.add(grid(12, field(c.proposer().username() + " verir", new JScrollPane(give)),
                field(c.counterparty().username() + " verir", new JScrollPane(want))), BorderLayout.CENTER);
        panel.add(row(field("Eklenecek bakiye (TRY)", balance),
                new ThemedLabel("Komisyon ve şartlar ilk teklifteki gibi kalır.", Font.PLAIN, 12, true)), BorderLayout.SOUTH);
        panel.setPreferredSize(new Dimension(720, 400));

        int answer = JOptionPane.showConfirmDialog(frame, panel, "Karşı Teklif – #" + shortId(offer),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (answer == JOptionPane.OK_OPTION) {
            run(() -> {
                coordinator.counterTrade(offer.id(), give.getSelectedValuesList(),
                        want.getSelectedValuesList(), money(balance));
                countered.add(offer.id());
            });
        }
    }

    // ===== 4. Fiyat & İzleme =====
    private JComponent priceTab() {
        JComboBox<User> watcher = new JComboBox<>(users.toArray(new User[0]));
        watcher.setRenderer(renderer(User::username));
        JComboBox<Item> watchItem = itemBox();
        ModernButton addWatch = new ModernButton("İzlemeye Ekle", Kind.PRIMARY);
        addWatch.addActionListener(e -> run(() ->
                watchlist.add((User) watcher.getSelectedItem(), (Item) watchItem.getSelectedItem())));

        JComboBox<Item> priceItem = itemBox();
        JSpinner newPrice = moneySpinner(80);
        ModernButton update = new ModernButton("Güncelle", Kind.PRIMARY);
        update.addActionListener(e -> run(() -> {
            Item item = (Item) priceItem.getSelectedItem();
            Money price = money(newPrice);
            priceTracker.updatePrice(item, price);
            lastPrices.put(item, price);
        }));

        JPanel forms = grid(16,
                card("İzleme Listesi", "Seçilen kullanıcı eşyayı takibe alır.",
                        row(field("Kullanıcı", watcher), field("Eşya", watchItem), addWatch)),
                card("Fiyat Güncelle", "Fiyat düşerse izleyenlere haber gider.",
                        row(field("Eşya", priceItem), field("Yeni fiyat (TRY)", newPrice), update)));

        JPanel panel = clear(new JPanel(new BorderLayout(0, 16)));
        panel.add(forms, BorderLayout.NORTH);
        panel.add(card("Fiyatlar", null, tableScroll(priceTable)), BorderLayout.CENTER);
        return page(panel);
    }

    private void refreshPrices() {
        priceModel.setRowCount(0);
        for (Item i : allItems) {
            String watchers = watchlist.watchersOf(i).stream().map(User::username).collect(Collectors.joining(", "));
            priceModel.addRow(new Object[]{i.name(), rarityName(i.rarity()), money(i.marketValue()),
                    money(price(i)), watchers.isEmpty() ? "-" : watchers});
        }
    }

    // ===== 5. Eşleşme =====
    private JComponent matchTab() {
        matchTable.getColumnModel().getColumn(5).setCellRenderer(new BadgeRenderer());
        widths(matchTable, 40, 80, 90, 90, 90, 130, 150);
        matchTable.getColumnModel().getColumn(6).setCellRenderer(new ScoreRenderer());

        JComboBox<Rarity> rarity = new JComboBox<>(Rarity.values());
        rarity.setSelectedItem(Rarity.EPIC);
        rarity.setRenderer(renderer(TakasApp::rarityName));
        JSpinner min = moneySpinner(50);
        JSpinner max = moneySpinner(120);
        ThemedLabel summary = new ThemedLabel("Ölçütleri seçip Öner düğmesine basın.", Font.PLAIN, 12, true);
        ModernButton suggest = new ModernButton("Öner", Kind.PRIMARY);
        suggest.addActionListener(e -> run(() -> {
            MatchCriteria criteria = new MatchCriteria((Rarity) rarity.getSelectedItem(), money(min), money(max));
            matchRefresh = () -> showMatches(criteria, summary);   // refreshAll çalıştırır
        }));

        JPanel results = clear(new JPanel(new BorderLayout(0, 10)));
        results.add(summary, BorderLayout.NORTH);
        results.add(tableScroll(matchTable), BorderLayout.CENTER);
        JPanel panel = clear(new JPanel(new BorderLayout(0, 16)));
        panel.add(card("Ne arıyorsun?", null,
                row(field("En az nadirlik", rarity), field("En düşük fiyat (TRY)", min),
                        field("En yüksek fiyat (TRY)", max), suggest)), BorderLayout.NORTH);
        panel.add(card("Öneriler", null, results), BorderLayout.CENTER);
        return page(panel);
    }

    private void showMatches(MatchCriteria criteria, ThemedLabel summary) {
        List<TradeOffer> open = offers.stream()
                .filter(o -> isOpen(o) && o.contract().unmetCondition().isEmpty()).collect(Collectors.toList());
        List<MatchScore> result = matchmaking.suggest(criteria, open, open.size());
        matchModel.setRowCount(0);
        int rank = 1;
        for (MatchScore s : result) {
            TradeContract c = s.offer().contract();
            matchModel.addRow(new Object[]{rank++, shortId(s.offer()), c.proposer().username(),
                    names(c.offeredItems()), names(c.requestedItems()), s.offer().stateName(), s.score()});
        }
        summary.setText(open.isEmpty() ? "Açık teklif yok. Önce teklif gönderin, kabul etmeden buraya gelin."
                : open.size() + " açık teklif değerlendirildi, " + result.size()
                + " öneri (eşik " + String.format("%.2f", MATCH_THRESHOLD) + ")");
    }

    // ===== Ortak yardımcılar =====
    /** Her işlemi çalıştırır; çekirdekten gelen hatayı mesaj kutusunda gösterir ve ekranı yeniler. */
    private void run(Runnable action) {
        try {
            action.run();
        } catch (IllegalTransitionException e) {
            error("Geçersiz durum geçişi", e);
        } catch (InvalidContractException e) {
            error("Geçersiz sözleşme", e);
        } catch (RuntimeException e) {
            error("Hata", e);
        }
        refreshAll();
    }

    private void error(String title, RuntimeException e) {
        JOptionPane.showMessageDialog(frame, e.getMessage(), title, JOptionPane.ERROR_MESSAGE);
    }

    private void info(String message, String title) {
        JOptionPane.showMessageDialog(frame, message, title, JOptionPane.INFORMATION_MESSAGE);
    }

    private void refreshAll() {
        refreshCreateLists();
        refreshOffers();
        refreshPrices();
        refreshOverview();
        matchRefresh.run();
        if (frame != null) frame.repaint();   // açılır listelerdeki fiyatlar da tazelensin
    }

    private List<Item> itemsOf(User user) {
        return user == null ? List.of() : List.copyOf(inventories.get(user).items());
    }

    private static void fill(DefaultListModel<Item> model, List<Item> items) {
        if (items.equals(Collections.list(model.elements()))) return;   // değişmediyse seçim korunur
        model.clear();
        items.forEach(model::addElement);
    }

    private static void preselect(JList<Item> list, DefaultListModel<Item> model, List<Item> selected) {
        for (int i = 0; i < model.size(); i++) {
            if (selected.contains(model.get(i))) list.addSelectionInterval(i, i);
        }
    }

    private JList<Item> itemList(DefaultListModel<Item> model) {
        JList<Item> list = new JList<>(model);
        list.setSelectionModel(new DefaultListSelectionModel() {   // tıklama seçer, ikinci tıklama bırakır (Ctrl gerekmez)
            private boolean handled;
            @Override public void setSelectionInterval(int a, int b) {
                if (handled) return;
                handled = getValueIsAdjusting();
                if (a == b && isSelectedIndex(a)) removeSelectionInterval(a, b);
                else addSelectionInterval(a, b);
            }
            @Override public void setValueIsAdjusting(boolean adjusting) {
                handled = false;
                super.setValueIsAdjusting(adjusting);
            }
        });
        list.setCellRenderer(new ItemTile(this::price));
        list.setLayoutOrientation(JList.HORIZONTAL_WRAP);
        list.setVisibleRowCount(-1);
        list.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return list;
    }

    private JComboBox<Item> itemBox() {
        JComboBox<Item> box = new JComboBox<>(allItems.toArray(new Item[0]));
        box.setRenderer(renderer(this::itemLabel));
        return box;
    }

    /** Son bilinen fiyat; hiç güncellenmediyse piyasa değeri. */
    private Money price(Item i) { return lastPrices.getOrDefault(i, i.marketValue()); }

    private String itemLabel(Item i) {
        return i.name() + " · " + money(price(i));
    }

    private static <T> DefaultListCellRenderer renderer(Function<T, String> label) {
        return new DefaultListCellRenderer() {
            @Override
            @SuppressWarnings("unchecked")
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean selected, boolean focus) {
                String text = value == null ? "" : label.apply((T) value);
                super.getListCellRendererComponent(list, text, index, selected, false);
                setBorder(new EmptyBorder(4, 6, 4, 6));
                return this;
            }
        };
    }

    private static JSpinner moneySpinner(double initial) {
        JSpinner spinner = new JSpinner(new SpinnerNumberModel(initial, 0.0, 100000.0, 5.0));
        ((JSpinner.DefaultEditor) spinner.getEditor()).getTextField().setColumns(6);
        return spinner;
    }

    private static Money money(JSpinner spinner) {
        return Money.of(((Number) spinner.getValue()).doubleValue(), TRY);
    }

    private static String money(Money m) {
        return m.amount().stripTrailingZeros().toPlainString() + " " + m.currency();
    }

    private static String names(List<Item> items) {
        return items.isEmpty() ? "-" : items.stream().map(Item::name).collect(Collectors.joining(", "));
    }

    private static String shortId(TradeOffer offer) {
        return offer.id().substring(0, 8);
    }

    private static DefaultTableModel table(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
    }

    // ===== Yerleşim yardımcıları =====
    private static <T extends JComponent> T clear(T c) {
        c.setOpaque(false);
        return c;
    }

    /** Sekme sayfası: tema arka planı + kenar boşluğu. */
    private static JComponent page(JComponent content) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBorder(new EmptyBorder(12, 20, 20, 14));
        p.add(content, BorderLayout.CENTER);
        return p;
    }

    /** Başlıklı kart. */
    private static Card card(String title, String subtitle, JComponent content) {
        Card c = new Card(new BorderLayout(0, 14));
        JPanel head = clear(new JPanel(new GridLayout(0, 1, 0, 2)));
        head.add(new ThemedLabel(title, Font.BOLD, 15, false));
        if (subtitle != null) head.add(new ThemedLabel(subtitle, Font.PLAIN, 12, true));
        c.add(head, BorderLayout.NORTH);
        c.add(content, BorderLayout.CENTER);
        return c;
    }

    /** Üstte küçük gri etiket, altında bileşen. */
    private static JComponent field(String caption, JComponent c) {
        if (c instanceof JComboBox || c instanceof JSpinner) {
            int extra = c instanceof JComboBox ? Math.round(22 * SCALE) : 0;   // uzun seçenek kesilmesin
            c.setPreferredSize(new Dimension(c.getPreferredSize().width + extra, 40));
        }
        JPanel p = clear(new JPanel(new BorderLayout(0, 6)));
        p.add(new ThemedLabel(caption, Font.PLAIN, 12, true), BorderLayout.NORTH);
        p.add(c, BorderLayout.CENTER);
        return p;
    }

    /** Alt alta iki satır yazı. */
    private static JPanel stacked(JComponent top, JComponent bottom) {
        JPanel p = clear(new JPanel(new GridLayout(2, 1, 0, 2)));
        p.add(top);
        p.add(bottom);
        return p;
    }

    /** Eşit genişlikte yan yana bileşenler. */
    private static JPanel grid(int gap, JComponent... cs) {
        JPanel p = clear(new JPanel(new GridLayout(1, cs.length, gap, gap)));
        Arrays.stream(cs).forEach(p::add);
        return p;
    }

    /** Doğal boyutlarında, alta hizalı, soldan dizilen bileşenler. */
    private static JPanel row(Component... cs) {
        JPanel p = clear(new JPanel(new GridBagLayout()));
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridy = 0;
        gc.anchor = GridBagConstraints.LAST_LINE_START;
        gc.insets = new Insets(0, 0, 0, 10);
        for (int i = 0; i < cs.length; i++) {
            gc.gridx = i;
            p.add(cs[i], gc);
        }
        gc.gridx = cs.length;
        gc.weightx = 1;
        p.add(Box.createHorizontalGlue(), gc);
        return p;
    }

    private static JComponent centered(JComponent c) {
        JPanel p = clear(new JPanel(new GridBagLayout()));
        p.add(c);
        return p;
    }

    private static JScrollPane tableScroll(JTable t) {
        JScrollPane sp = new JScrollPane(t);
        sp.setBorder(new EmptyBorder(0, 0, 0, 0));
        return sp;
    }

    // =====================================================================
    // Görünüm: tema, renkler ve özel çizilen bileşenler (sadece JDK Swing)
    // =====================================================================
    private static final String UI_FONT = "Segoe UI";
    /** Ekran genişliği: yazı boyu, yan menü ve bildirim paneli buna göre ayarlanır (projeksiyonda da sığsın). */
    private static final int SCREEN = GraphicsEnvironment.isHeadless() ? 1920 : Toolkit.getDefaultToolkit().getScreenSize().width;
    private static final float SCALE = SCREEN >= 1700 ? 1.15f : SCREEN >= 1450 ? 1f : 0.9f;
    private static final int BASE = Math.round(13 * SCALE);
    private static final Color LOG_BG = new Color(0x111827);

    /** Açık/koyu temanın renk takımı. Tek vurgu rengi: mavi. */
    private static final class Palette {
        final boolean dark;
        final Color bg, surface, zebra, border, text, muted, accent, accentHover, danger, dangerSoft, dangerSoftHover, selection;

        Palette(boolean dark, int bg, int surface, int zebra, int border, int text, int muted, int accent,
                int accentHover, int danger, int dangerSoft, int dangerSoftHover, int selection) {
            this.dark = dark;
            this.bg = new Color(bg);
            this.surface = new Color(surface);
            this.zebra = new Color(zebra);
            this.border = new Color(border);
            this.text = new Color(text);
            this.muted = new Color(muted);
            this.accent = new Color(accent);
            this.accentHover = new Color(accentHover);
            this.danger = new Color(danger);
            this.dangerSoft = new Color(dangerSoft);
            this.dangerSoftHover = new Color(dangerSoftHover);
            this.selection = new Color(selection);
        }
    }

    private static final Palette LIGHT = new Palette(false, 0xF3F5F9, 0xFFFFFF, 0xF7F9FC, 0xE1E5EC, 0x1F2937,
            0x6B7280, 0x3B5BDB, 0x2F49B5, 0xDC2626, 0xFDECEC, 0xFAD4D4, 0xE0E7FF);
    private static final Palette DARK = new Palette(true, 0x15181E, 0x1F232B, 0x252A33, 0x343A46, 0xE5E7EB,
            0x9CA3AF, 0x3B82F6, 0x60A5FA, 0xF87171, 0x3B2226, 0x4C2A2F, 0x1E3A5F);
    private static Palette P = LIGHT;

    /** Metal L&F'yi düz temayla kurar ve bileşen varsayılanlarını palete göre ayarlar. */
    static void installTheme(Palette p) {
        P = p;
        MetalLookAndFeel.setCurrentTheme(new FlatMetalTheme(p));
        try {
            UIManager.setLookAndFeel(new MetalLookAndFeel());
        } catch (UnsupportedLookAndFeelException e) {
            throw new IllegalStateException(e);
        }
        ColorUIResource bg = res(p.bg), surface = res(p.surface), text = res(p.text), muted = res(p.muted),
                sel = res(p.selection);
        FontUIResource regular = new FontUIResource(UI_FONT, Font.PLAIN, BASE);
        FontUIResource bold = new FontUIResource(UI_FONT, Font.BOLD, BASE);
        BorderUIResource input = new BorderUIResource(new RoundBorder(10, 4, 8));
        BorderUIResource line = new BorderUIResource(new LineBorder(p.border));
        BorderUIResource none = new BorderUIResource(new EmptyBorder(0, 0, 0, 0));

        Object[] defaults = {
            "Panel.background", bg,
            "Label.foreground", text,
            "OptionPane.background", bg, "OptionPane.messageForeground", text,
            "Viewport.background", surface,
            "ScrollPane.background", surface, "ScrollPane.border", new BorderUIResource(new RoundBorder(10, 3, 3)),
            "ScrollBar.width", 10,
            "Table.background", surface, "Table.foreground", text, "Table.font", regular,
            "Table.selectionBackground", sel, "Table.selectionForeground", text,
            "Table.gridColor", res(p.border), "Table.showGrid", Boolean.FALSE, "Table.focusCellHighlightBorder", none,
            "TableHeader.background", surface, "TableHeader.foreground", muted, "TableHeader.font", bold,
            "List.background", surface, "List.foreground", text, "List.font", regular,
            "List.selectionBackground", sel, "List.selectionForeground", text,
            "FormattedTextField.background", surface, "FormattedTextField.foreground", text,
            "FormattedTextField.caretForeground", text, "FormattedTextField.font", regular,
            "FormattedTextField.selectionBackground", sel, "FormattedTextField.selectionForeground", text,
            "FormattedTextField.border", input,
            "Spinner.background", surface, "Spinner.foreground", text, "Spinner.font", regular, "Spinner.border", input,
            "ComboBox.background", surface, "ComboBox.foreground", text, "ComboBox.font", regular,
            "ComboBox.selectionBackground", sel, "ComboBox.selectionForeground", text, "ComboBox.border", input,
            "PopupMenu.background", surface, "PopupMenu.border", line,
            "Button.font", bold, "Button.background", surface, "Button.foreground", text, "Button.select", sel,
            "OptionPane.okButtonText", "Tamam", "OptionPane.cancelButtonText", "Vazgeç",
            "SplitPane.background", bg, "SplitPane.border", none, "SplitPaneDivider.border", none, "SplitPane.dividerSize", 6,
            "ToolTip.background", surface, "ToolTip.foreground", text, "ToolTip.border", line,
            "ScrollBarUI", ThinScrollBarUI.class.getName(), ThinScrollBarUI.class.getName(), ThinScrollBarUI.class,
            "ComboBoxUI", FlatComboUI.class.getName(), FlatComboUI.class.getName(), FlatComboUI.class,
            "SpinnerUI", FlatSpinnerUI.class.getName(), FlatSpinnerUI.class.getName(), FlatSpinnerUI.class,
            "SplitPaneUI", "javax.swing.plaf.basic.BasicSplitPaneUI",
        };
        for (int i = 0; i < defaults.length; i += 2) UIManager.put(defaults[i], defaults[i + 1]);
    }

    /** Metal'in 3B gölgelerini paletten gelen düz renklerle değiştirir; yazı tipi Segoe UI, ekrana göre 12–15. */
    private static final class FlatMetalTheme extends DefaultMetalTheme {
        private final Palette p;
        private final FontUIResource font = new FontUIResource(UI_FONT, Font.PLAIN, BASE);

        FlatMetalTheme(Palette p) { this.p = p; }

        @Override public String getName() { return "Takas"; }
        @Override protected ColorUIResource getPrimary1() { return res(p.accent); }
        @Override protected ColorUIResource getPrimary2() { return res(p.border); }
        @Override protected ColorUIResource getPrimary3() { return res(p.selection); }
        @Override protected ColorUIResource getSecondary1() { return res(p.border); }
        @Override protected ColorUIResource getSecondary2() { return res(p.border); }
        @Override protected ColorUIResource getSecondary3() { return res(p.bg); }
        @Override protected ColorUIResource getBlack() { return res(p.text); }
        @Override protected ColorUIResource getWhite() { return res(p.surface); }
        @Override public FontUIResource getControlTextFont() { return font; }
        @Override public FontUIResource getSystemTextFont() { return font; }
        @Override public FontUIResource getUserTextFont() { return font; }
        @Override public FontUIResource getMenuTextFont() { return font; }
        @Override public FontUIResource getWindowTitleFont() { return font; }
        @Override public FontUIResource getSubTextFont() { return font; }
    }

    private enum Kind { PRIMARY, SECONDARY, DANGER }

    /** Yuvarlatılmış düğme: birincil (dolgulu mavi), ikincil (kenarlı), tehlike (kırmızımsı). */
    private static final class ModernButton extends JButton {
        private final Kind kind;

        ModernButton(String text, Kind kind) {
            super(text);
            this.kind = kind;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setBorder(new EmptyBorder(8, 18, 8, 18));
            setFont(font(Font.BOLD, 13));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override public Color getForeground() {
            if (kind == null) return super.getForeground();   // üst sınıf kurucusu sırasında
            return switch (kind) {
                case PRIMARY -> Color.WHITE;
                case DANGER -> P.danger;
                case SECONDARY -> P.text;
            };
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = smooth(g);
            int w = getWidth(), h = getHeight();
            boolean hot = getModel().isRollover() || getModel().isPressed();
            switch (kind) {
                case PRIMARY -> {
                    g2.setColor(hot ? P.accentHover : P.accent);
                    g2.fillRoundRect(0, 0, w, h, 10, 10);
                }
                case DANGER -> {
                    g2.setColor(hot ? P.dangerSoftHover : P.dangerSoft);
                    g2.fillRoundRect(0, 0, w, h, 10, 10);
                    g2.setColor(alpha(P.danger, 110));
                    g2.drawRoundRect(0, 0, w - 1, h - 1, 10, 10);
                }
                case SECONDARY -> {
                    g2.setColor(hot ? mix(P.surface, P.accent, 0.08) : P.surface);
                    g2.fillRoundRect(0, 0, w, h, 10, 10);
                    g2.setColor(P.border);
                    g2.drawRoundRect(0, 0, w - 1, h - 1, 10, 10);
                }
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** Rengi temadan okunan etiket (normal ya da gri). */
    private static final class ThemedLabel extends JLabel {
        private final boolean muted;

        ThemedLabel(String text, int style, int size, boolean muted) {
            super(text);
            this.muted = muted;
            setFont(font(style, size));
        }

        @Override public Color getForeground() { return muted ? P.muted : P.text; }
    }

    /** Hap şeklinde renkli etiket (eşya, şüpheli). */
    private static final class Tag extends JLabel {
        private final Color color;

        Tag(String text, Color color) {
            super(text);
            this.color = color;
            setFont(font(Font.BOLD, 11));
            setBorder(new EmptyBorder(3, 9, 3, 9));
        }

        @Override public Color getForeground() { return color == null ? super.getForeground() : tint(color); }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = smooth(g);
            g2.setColor(alpha(color, P.dark ? 64 : 28));
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** Yuvarlatılmış, kenarlı kart paneli. */
    private static class Card extends JPanel {
        boolean selected;
        boolean outline = true;
        Color fill;   // null → tema yüzey rengi

        Card(LayoutManager layout) {
            super(layout);
            setOpaque(false);
            setBorder(new EmptyBorder(16, 18, 18, 18));
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = smooth(g);
            int w = getWidth(), h = getHeight();
            g2.setColor(fill != null ? fill : P.surface);
            g2.fillRoundRect(0, 0, w - 1, h - 1, 16, 16);
            if (selected) {
                g2.setColor(P.accent);
                g2.setStroke(new BasicStroke(2f));
                g2.drawRoundRect(1, 1, w - 3, h - 3, 16, 16);
            } else if (outline) {
                g2.setColor(P.border);
                g2.drawRoundRect(0, 0, w - 1, h - 1, 16, 16);
            }
            g2.dispose();
        }
    }

    /** Giriş alanları için yuvarlatılmış kenarlık. */
    private static final class RoundBorder extends AbstractBorder {
        private final int arc, vertical, horizontal;

        RoundBorder(int arc, int vertical, int horizontal) {
            this.arc = arc;
            this.vertical = vertical;
            this.horizontal = horizontal;
        }

        @Override public void paintBorder(Component c, Graphics g, int x, int y, int w, int h) {
            Graphics2D g2 = smooth(g);
            g2.setColor(c.hasFocus() ? P.accent : P.border);
            g2.drawRoundRect(x, y, w - 1, h - 1, arc, arc);
            g2.dispose();
        }

        @Override public Insets getBorderInsets(Component c) {
            return new Insets(vertical, horizontal, vertical, horizontal);
        }

        @Override public Insets getBorderInsets(Component c, Insets insets) {
            insets.set(vertical, horizontal, vertical, horizontal);
            return insets;
        }
    }

    /** Combo ve spinner için düz ok düğmesi. */
    private static final class ArrowButton extends JButton {
        private final int direction;

        ArrowButton(int direction) {
            this.direction = direction;
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setFocusable(false);
            setRolloverEnabled(true);
            setBorder(new EmptyBorder(0, 0, 0, 0));
        }

        @Override public Dimension getPreferredSize() { return new Dimension(22, 12); }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = smooth(g);
            g2.setColor(getModel().isRollover() ? P.accent : P.muted);
            g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            int cx = getWidth() / 2, cy = getHeight() / 2, s = Math.max(2, Math.min(4, getHeight() / 3));
            int d = direction == SwingConstants.NORTH ? -1 : 1;
            g2.drawPolyline(new int[]{cx - s, cx, cx + s}, new int[]{cy - d * s / 2, cy + d * s / 2, cy - d * s / 2}, 3);
            g2.dispose();
        }
    }

    // ----- Yan menü -----
    private static final Color SIDE_TOP = new Color(0x111C3A), SIDE_BOTTOM = new Color(0x0B1226);

    private static final class LogoIcon implements Icon {
        @Override public int getIconWidth() { return 34; }
        @Override public int getIconHeight() { return 34; }
        @Override public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = smooth(g);
            g2.translate(x, y);
            g2.setPaint(new GradientPaint(0, 0, new Color(0x6D8BFF), 34, 34, new Color(0x3B5BDB)));
            g2.fillRoundRect(0, 0, 34, 34, 11, 11);
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawLine(9, 13, 25, 13);
            g2.drawPolyline(new int[]{20, 25, 20}, new int[]{8, 13, 18}, 3);
            g2.drawLine(9, 22, 25, 22);
            g2.drawPolyline(new int[]{14, 9, 14}, new int[]{17, 22, 27}, 3);
            g2.dispose();
        }
    }

    private static final class NavButton extends JButton {
        private final int glyph;
        boolean active;

        NavButton(String text, int glyph) {
            super(text);
            this.glyph = glyph;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setHorizontalAlignment(SwingConstants.LEFT);
            setBorder(new EmptyBorder(11, 44, 11, 12));
            setFont(font(Font.BOLD, 13));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override public Color getForeground() { return active ? Color.WHITE : new Color(0xAEB9D6); }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = smooth(g);
            if (active || getModel().isRollover()) {
                g2.setColor(active ? new Color(0x3B5BDB) : new Color(255, 255, 255, 22));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
            }
            g2.translate(15, getHeight() / 2 - 9);
            g2.setColor(getForeground());
            g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            switch (glyph) {
                case 0 -> { for (int i = 0; i < 4; i++) g2.drawRoundRect(1 + i % 2 * 9, 1 + i / 2 * 9, 6, 6, 2, 2); }
                case 1 -> { g2.drawOval(1, 1, 16, 16); g2.drawLine(9, 5, 9, 13); g2.drawLine(5, 9, 13, 9); }
                case 2 -> { for (int i = 0; i < 3; i++) { g2.fillOval(0, 2 + i * 6, 3, 3); g2.drawLine(7, 3 + i * 6, 17, 3 + i * 6); } }
                case 3 -> { g2.drawPolyline(new int[]{1, 6, 10, 17}, new int[]{4, 9, 6, 14}, 4); g2.drawPolyline(new int[]{12, 17, 17}, new int[]{14, 14, 9}, 3); }
                case 4 -> { g2.drawOval(1, 1, 16, 16); g2.drawOval(5, 5, 8, 8); g2.fillOval(8, 8, 3, 3); }
                default -> { g2.drawOval(2, 2, 14, 14); g2.fillArc(2, 2, 14, 14, 90, 180); }
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    // ----- Genel Bakış bileşenleri -----
    /** Üstteki sayaç kutusu; rengi ilgili durumun rengi. */
    private static final class StatTile extends Card {
        private final ThemedLabel number = new ThemedLabel("0", Font.BOLD, 28, false);
        private final Color color;

        StatTile(String caption, String state) {
            super(new BorderLayout(SCREEN >= 1450 ? 14 : 8, 0));
            this.color = stateColor(state);
            setBorder(SCREEN >= 1450 ? new EmptyBorder(12, 20, 12, 18) : new EmptyBorder(12, 14, 12, 8));
            add(number, BorderLayout.WEST);
            add(new ThemedLabel(caption, Font.PLAIN, 13, true), BorderLayout.CENTER);
        }

        void value(long n) { text(String.valueOf(n)); }

        void text(String s) { number.setText(s); }

        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (getWidth() < 200) return;   // dar ekranda yazıya yer kalsın
            Graphics2D g2 = smooth(g);
            g2.setColor(alpha(color, P.dark ? 90 : 40));
            g2.fillOval(getWidth() - 38, getHeight() / 2 - 10, 20, 20);
            g2.setColor(tint(color));
            g2.fillOval(getWidth() - 32, getHeight() / 2 - 4, 8, 8);
            g2.dispose();
        }
    }

    /** Baş harf ve çevresinde itibar halkası. */
    private static final class Avatar extends JComponent {
        private final User user;

        Avatar(User user) {
            this.user = user;
            setPreferredSize(new Dimension(54, 54));
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = smooth(g);
            int y = (getHeight() - 52) / 2;
            g2.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.setColor(P.border);
            g2.drawOval(2, y + 2, 48, 48);
            g2.setColor(P.accent);
            g2.drawArc(2, y + 2, 48, 48, 90, -360 * user.reputation() / 100);
            g2.setColor(mix(P.surface, P.accent, P.dark ? 0.28 : 0.12));
            g2.fillOval(8, y + 8, 36, 36);
            g2.setColor(tint(P.accent));
            g2.setFont(font(Font.BOLD, 17));
            FontMetrics fm = g2.getFontMetrics();
            String s = user.username().substring(0, 1);
            g2.drawString(s, 26 - fm.stringWidth(s) / 2, y + 26 - fm.getHeight() / 2 + fm.getAscent());
            g2.dispose();
        }
    }

    /** Kart içinde eşya karosu; simge, kalan yüksekliğe göre büyür. */
    private static final class ItemPanel extends JComponent {
        private final Item item;
        private final Money price;
        private final boolean locked;

        ItemPanel(Item item, Money price, boolean locked) {
            this.item = item;
            this.price = price;
            this.locked = locked;
            setPreferredSize(new Dimension(100, 60));
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = smooth(g);
            Color c = rarityColor(item.rarity());
            int w = getWidth(), h = getHeight();
            g2.setPaint(new GradientPaint(0, 0, alpha(c, P.dark ? 60 : 34), 0, h, alpha(c, P.dark ? 24 : 10)));
            g2.fillRoundRect(0, 0, w, h, 16, 16);
            if (h < 130) {   // alçak ekran: simge solda, yazı sağda
                int a = Math.min(h - 16, Math.min(48, w / 3));
                ItemArt.paint(g2, item, c, 10, (h - a) / 2, a);
                g2.setFont(font(Font.BOLD, 13));
                g2.setColor(P.text);
                g2.drawString(item.name(), a + 20, h / 2 - 2);
                g2.setFont(font(Font.PLAIN, 11));
                g2.setColor(tint(c));
                g2.drawString(money(price), a + 20, h / 2 + 15);
                g2.dispose();
                return;
            }
            int art = Math.max(30, Math.min(132, Math.min(w - 40, h - 104))), y = (h - art - 78) / 2;
            ItemArt.paint(g2, item, c, (w - art) / 2, y, art);
            ItemTile.text(g2, item.name() + (locked ? " (kilitli)" : ""), font(Font.BOLD, 16), P.text, w, y + art + 28);
            ItemTile.text(g2, rarityName(item.rarity()), font(Font.BOLD, 12), tint(c), w, y + art + 49);
            ItemTile.text(g2, money(price), font(Font.PLAIN, 13), P.muted, w, y + art + 70);
            g2.dispose();
        }
    }

    /** Teklif formundaki seçilebilir eşya karosu. */
    private static final class ItemTile extends JComponent implements ListCellRenderer<Item> {
        private final Function<Item, Money> price;
        private Item item;
        private boolean on;

        ItemTile(Function<Item, Money> price) {
            this.price = price;
            setPreferredSize(new Dimension(190, 204));
        }

        @Override public Component getListCellRendererComponent(JList<? extends Item> list, Item value, int index,
                                                                boolean selected, boolean focus) {
            item = value;
            on = selected;
            return this;
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = smooth(g);
            Color c = rarityColor(item.rarity());
            int w = getWidth() - 10, h = getHeight() - 10;
            g2.translate(5, 5);
            g2.setColor(on ? mix(P.surface, P.accent, P.dark ? 0.25 : 0.10) : alpha(c, P.dark ? 34 : 14));
            g2.fillRoundRect(0, 0, w, h, 16, 16);
            g2.setColor(on ? P.accent : P.border);
            g2.setStroke(new BasicStroke(on ? 2.4f : 1f));
            g2.drawRoundRect(1, 1, w - 2, h - 2, 16, 16);
            ItemArt.paint(g2, item, c, (w - 88) / 2, 18, 88);
            text(g2, item.name(), font(Font.BOLD, 15), P.text, w, 132);
            text(g2, rarityName(item.rarity()), font(Font.BOLD, 12), tint(c), w, 152);
            text(g2, money(price.apply(item)), font(Font.PLAIN, 13), P.muted, w, 173);
            if (on) {
                g2.setColor(P.accent);
                g2.fillOval(w - 28, 8, 20, 20);
                check(g2, w - 18, 18, Color.WHITE);
            }
            g2.dispose();
        }

        private static void text(Graphics2D g2, String s, Font f, Color c, int w, int y) {
            g2.setFont(f);
            g2.setColor(c);
            g2.drawString(s, (w - g2.getFontMetrics().stringWidth(s)) / 2, y);
        }
    }

    /** Teklifin durum makinesindeki yolu: geçilen adımlar dolu, şu anki adım vurgulu. Sadece gösterir, karar vermez. */
    private static final class FlowView extends JComponent {
        private static final String[] STEPS = {"Taslak", "Teklif Edildi", "Karşı Teklif", "Eşya Kilitlendi", "Tamamlandı"};
        private String title, state, reason;
        private boolean countered;

        FlowView() { setPreferredSize(new Dimension(420, 112)); }

        void show(String title, String state, boolean countered, String reason) {
            this.title = title;
            this.state = state;
            this.countered = countered;
            this.reason = reason;
            repaint();
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = smooth(g);
            int n = STEPS.length, w = getWidth(), cell = w / n, y = 46, r = 15;
            boolean cancelled = "İptal Edildi".equals(state), done = "Tamamlandı".equals(state);
            boolean lockedBefore = done || "güvenlik reddi".equals(reason) || "yetersiz bakiye".equals(reason);
            int now = state == null ? -1 : cancelled || done ? n - 1 : Arrays.asList(STEPS).indexOf(state);
            g2.setFont(font(Font.PLAIN, 12));
            g2.setColor(P.muted);
            g2.drawString(title == null ? "Henüz teklif seçilmedi ya da oluşturulmadı." : title, 4, 14);
            for (int i = 0; i < n; i++) {
                int x = cell * i + cell / 2;
                boolean passed = i < now && (i != 2 || countered) && (i != 3 || lockedBefore);
                Color c = i == now ? stateColor(state) : passed ? stateColor("Tamamlandı") : P.border;
                if (i > 0) {
                    g2.setColor(i <= now ? alpha(stateColor(cancelled && i == n - 1 ? state : "Tamamlandı"), 120) : P.border);
                    g2.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g2.drawLine(x - cell + r + 6, y, x - r - 6, y);
                }
                if (i == now) {
                    g2.setColor(alpha(c, 50));
                    g2.fillOval(x - r - 5, y - r - 5, 2 * r + 10, 2 * r + 10);
                }
                g2.setColor(i == now || passed ? c : P.surface);
                g2.fillOval(x - r, y - r, 2 * r, 2 * r);
                g2.setStroke(new BasicStroke(2f));
                g2.setColor(c);
                g2.drawOval(x - r, y - r, 2 * r, 2 * r);
                if (passed || (i == now && done)) check(g2, x, y, Color.WHITE);
                else if (i == now && cancelled) {
                    g2.setColor(Color.WHITE);
                    g2.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g2.drawLine(x - 4, y - 4, x + 4, y + 4);
                    g2.drawLine(x + 4, y - 4, x - 4, y + 4);
                } else if (i == now) {
                    g2.setColor(Color.WHITE);
                    g2.fillOval(x - 4, y - 4, 8, 8);
                }
                String label = cancelled && i == n - 1 ? "İptal Edildi" : STEPS[i];
                g2.setFont(font(i == now ? Font.BOLD : Font.PLAIN, 12));
                g2.setColor(i == now ? tint(c) : passed ? P.text : P.muted);
                g2.drawString(label, x - g2.getFontMetrics().stringWidth(label) / 2, y + r + 24);
                if (cancelled && i == n - 1 && reason != null) {
                    g2.setFont(font(Font.PLAIN, 11));
                    g2.setColor(P.muted);
                    g2.drawString(reason, x - g2.getFontMetrics().stringWidth(reason) / 2, y + r + 41);
                }
            }
            g2.dispose();
        }
    }

    /** Kart içinde küçük, yazı görünümlü düğme. */
    private static final class LinkButton extends JButton {
        LinkButton(String text) {
            super(text);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setBorder(new EmptyBorder(4, 4, 4, 0));
            setFont(font(Font.PLAIN, 12));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override public Color getForeground() { return getModel().isRollover() ? P.danger : P.muted; }
    }

    private static void check(Graphics2D g2, int x, int y, Color c) {
        g2.setColor(c);
        g2.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.drawPolyline(new int[]{x - 5, x - 1, x + 5}, new int[]{y, y + 4, y - 4}, 3);
    }

    /** İnce, oksuz, yuvarlak tutamaçlı kaydırma çubuğu. */
    public static final class ThinScrollBarUI extends BasicScrollBarUI {
        public static ComponentUI createUI(JComponent c) { return new ThinScrollBarUI(); }

        @Override protected JButton createDecreaseButton(int orientation) { return zeroButton(); }

        @Override protected JButton createIncreaseButton(int orientation) { return zeroButton(); }

        private static JButton zeroButton() {
            JButton b = new JButton();
            Dimension zero = new Dimension(0, 0);
            b.setPreferredSize(zero);
            b.setMinimumSize(zero);
            b.setMaximumSize(zero);
            return b;
        }

        @Override protected void paintTrack(Graphics g, JComponent c, Rectangle r) {
            Component parent = c.getParent();
            g.setColor(parent != null ? parent.getBackground() : P.surface);
            g.fillRect(r.x, r.y, r.width, r.height);
        }

        @Override protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
            if (r.isEmpty() || !scrollbar.isEnabled()) return;
            Graphics2D g2 = smooth(g);
            g2.setColor(alpha(P.muted, isDragging || isThumbRollover() ? 190 : 110));
            g2.fillRoundRect(r.x + 2, r.y + 2, r.width - 4, r.height - 4, 8, 8);
            g2.dispose();
        }
    }

    /** Düz combo: kenarlık RoundBorder, ok düğmesi çizgi. */
    public static final class FlatComboUI extends BasicComboBoxUI {
        public static ComponentUI createUI(JComponent c) { return new FlatComboUI(); }

        @Override protected JButton createArrowButton() { return new ArrowButton(SwingConstants.SOUTH); }

        @Override public void paintCurrentValueBackground(Graphics g, Rectangle b, boolean hasFocus) {
            g.setColor(comboBox.getBackground());
            g.fillRect(b.x, b.y, b.width, b.height);
        }

        @Override public void paintCurrentValue(Graphics g, Rectangle b, boolean hasFocus) {
            super.paintCurrentValue(g, b, false);
        }
    }

    /** Düz spinner: çizgi oklar. */
    public static final class FlatSpinnerUI extends BasicSpinnerUI {
        public static ComponentUI createUI(JComponent c) { return new FlatSpinnerUI(); }

        @Override protected Component createNextButton() {
            ArrowButton b = new ArrowButton(SwingConstants.NORTH);
            b.setName("Spinner.nextButton");
            installNextButtonListeners(b);
            return b;
        }

        @Override protected Component createPreviousButton() {
            ArrowButton b = new ArrowButton(SwingConstants.SOUTH);
            b.setName("Spinner.previousButton");
            installPreviousButtonListeners(b);
            return b;
        }
    }

    // ----- Tablolar -----
    private static JTable styledTable(DefaultTableModel model) {
        JTable t = new JTable(model);
        t.setDefaultRenderer(Object.class, new CellRenderer());
        t.getTableHeader().setDefaultRenderer(new HeaderRenderer());
        t.getTableHeader().setReorderingAllowed(false);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        applyTableStyle(t);
        return t;
    }

    /** Sütunların birbirine oranı. */
    private static void widths(JTable t, int... w) {
        for (int i = 0; i < w.length; i++) t.getColumnModel().getColumn(i).setPreferredWidth(w[i]);
    }

    /** Satır yüksekliği 44, ızgara yok. Tema değişiminden sonra tekrar uygulanır. */
    private static void applyTableStyle(JTable t) {
        t.setRowHeight(44);
        t.setShowGrid(false);
        t.setIntercellSpacing(new Dimension(0, 0));
        t.setFillsViewportHeight(true);
    }

    /** Zebra satırlı hücre. */
    private static class CellRenderer extends DefaultTableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                                                                 boolean focus, int row, int column) {
            super.getTableCellRendererComponent(t, value, selected, false, row, column);
            setBorder(new EmptyBorder(0, 12, 0, 12));
            setBackground(selected ? P.selection : row % 2 == 0 ? P.surface : P.zebra);
            setForeground(P.text);
            return this;
        }
    }

    /** Kalın, alt çizgili tablo başlığı. */
    private static final class HeaderRenderer extends DefaultTableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                                                                 boolean focus, int row, int column) {
            super.getTableCellRendererComponent(t, value, false, false, row, column);
            setFont(font(Font.BOLD, 13));
            setForeground(P.muted);
            setBackground(P.surface);
            setHorizontalAlignment(SwingConstants.LEFT);
            setBorder(new CompoundBorder(new MatteBorder(0, 0, 1, 0, P.border), new EmptyBorder(0, 12, 0, 12)));
            return this;
        }

        @Override public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            d.height = 42;
            return d;
        }
    }

    /** DURUM sütunu: renkli rozet. */
    private static final class BadgeRenderer extends CellRenderer {
        private String badge = "";

        @Override public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                                                                 boolean focus, int row, int column) {
            super.getTableCellRendererComponent(t, "", selected, false, row, column);
            badge = value == null ? "" : value.toString();
            return this;
        }

        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (badge.isEmpty()) return;
            Graphics2D g2 = smooth(g);
            g2.setFont(font(Font.BOLD, 12));
            FontMetrics fm = g2.getFontMetrics();
            Color c = stateColor(badge);
            int h = 26, w = fm.stringWidth(badge) + 30, x = 12, y = (getHeight() - h) / 2;
            g2.setColor(alpha(c, P.dark ? 64 : 30));
            g2.fillRoundRect(x, y, w, h, h, h);
            g2.setColor(tint(c));
            g2.fillOval(x + 10, y + h / 2 - 3, 6, 6);
            g2.drawString(badge, x + 21, y + (h - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }

    /** Puan sütunu: yüzde çubuğu. */
    private static final class ScoreRenderer extends CellRenderer {
        private double score;

        @Override public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                                                                 boolean focus, int row, int column) {
            super.getTableCellRendererComponent(t, "", selected, false, row, column);
            score = value instanceof Number n ? Math.max(0, Math.min(1, n.doubleValue())) : 0;
            return this;
        }

        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = smooth(g);
            int pad = 12, label = 54, bar = Math.max(20, getWidth() - 2 * pad - label), h = 8;
            int y = (getHeight() - h) / 2;
            g2.setColor(alpha(P.muted, 55));
            g2.fillRoundRect(pad, y, bar, h, h, h);
            g2.setColor(P.accent);
            g2.fillRoundRect(pad, y, (int) Math.round(bar * score), h, h, h);
            g2.setFont(font(Font.BOLD, 12));
            FontMetrics fm = g2.getFontMetrics();
            g2.setColor(P.text);
            g2.drawString("%" + Math.round(score * 100), pad + bar + 8, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }

    // ----- Bildirim paneline yönlendirilen System.out -----
    /** Baytları satır sonuna kadar biriktirir, UTF-8 çözer, [E-posta] / [WebSocket] / [Uygulama içi] etiketlerini renklendirir. */
    private static final class LogOutputStream extends OutputStream {
        private static final Map<String, Color> TAGS = Map.of(
                "[E-posta]", new Color(0xF59E0B),
                "[WebSocket]", new Color(0x22D3EE),
                "[Uygulama içi]", new Color(0xC084FC));
        private final JTextPane pane;
        private final ByteArrayOutputStream line = new ByteArrayOutputStream();

        LogOutputStream(JTextPane pane) { this.pane = pane; }

        @Override
        public synchronized void write(int b) {
            if (b == '\n') {
                String text = line.toString(StandardCharsets.UTF_8);
                line.reset();
                SwingUtilities.invokeLater(() -> appendLine(text));
            } else if (b != '\r') {
                line.write(b);
            }
        }

        private void appendLine(String text) {
            GuiNotifier.append(pane, "   ", GuiNotifier.TEXT, false);
            String rest = text;
            for (Map.Entry<String, Color> tag : TAGS.entrySet()) {
                if (text.startsWith(tag.getKey())) {
                    GuiNotifier.append(pane, tag.getKey(), tag.getValue(), true);
                    rest = text.substring(tag.getKey().length());
                    break;
                }
            }
            GuiNotifier.append(pane, rest + "\n", GuiNotifier.TEXT, false);
        }
    }

    // ----- Renk ve çizim yardımcıları -----
    private static Font font(int style, int size) { return new Font(UI_FONT, style, Math.round(size * SCALE)); }

    private static Font monoFont(int size) {
        boolean consolas = Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getAvailableFontFamilyNames()).contains("Consolas");
        return new Font(consolas ? "Consolas" : Font.MONOSPACED, Font.PLAIN, size);
    }

    private static ColorUIResource res(Color c) { return new ColorUIResource(c); }

    private static Color alpha(Color c, int a) { return new Color(c.getRed(), c.getGreen(), c.getBlue(), a); }

    private static Color mix(Color a, Color b, double t) {
        return new Color((int) (a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    /** Koyu temada rengi açar ki koyu zeminde okunsun. */
    private static Color tint(Color c) { return P.dark ? mix(c, Color.WHITE, 0.35) : c; }

    private static Graphics2D smooth(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Object hints = Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints");
        if (hints instanceof Map<?, ?> m) g2.addRenderingHints(m);
        else g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g2;
    }

    private static Color stateColor(String state) {
        return switch (state) {
            case "Teklif Edildi" -> new Color(0x2563EB);
            case "Karşı Teklif" -> new Color(0xEA580C);
            case "Eşya Kilitlendi" -> new Color(0x7C3AED);
            case "Tamamlandı" -> new Color(0x16A34A);
            case "İptal Edildi" -> new Color(0xDC2626);
            default -> new Color(0x6B7280);
        };
    }

    private static String rarityName(Rarity r) {
        return switch (r) {
            case COMMON -> "Sıradan";
            case RARE -> "Nadir";
            case EPIC -> "Epik";
            case LEGENDARY -> "Efsanevi";
        };
    }

    private static Color rarityColor(Rarity r) {
        return switch (r) {
            case COMMON -> new Color(0x6B7280);
            case RARE -> new Color(0x2563EB);
            case EPIC -> new Color(0x7C3AED);
            case LEGENDARY -> new Color(0xD97706);
        };
    }
}
