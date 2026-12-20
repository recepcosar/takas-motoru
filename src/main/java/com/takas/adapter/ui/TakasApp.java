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
import com.takas.domain.trade.CounterOfferedState;
import com.takas.domain.trade.IllegalTransitionException;
import com.takas.domain.trade.InvalidContractException;
import com.takas.domain.trade.OfferedState;
import com.takas.domain.trade.TradeContract;
import com.takas.domain.trade.TradeOffer;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import javax.swing.Box;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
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
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextPane;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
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
import javax.swing.plaf.basic.BasicTabbedPaneUI;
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
    private User selectedUser;                                      // Envanter kartlarında seçili kullanıcı
    private final JTextPane notifications = new JTextPane();

    private JFrame frame;
    private JTabbedPane tabs;
    private ModernButton themeButton;
    private final JPanel userCards = new JPanel(new GridLayout(1, 3, 16, 16));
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

        // Bildiricilerin System.out çıktısı Bildirimler paneline akar
        System.setOut(new PrintStream(new LogOutputStream(notifications), true, StandardCharsets.UTF_8));

        // Observer: GuiNotifier önce abone olur ki olay başlığı, alıcı satırlarından önce yazılsın
        GuiNotifier gui = new GuiNotifier(notifications);
        events.subscribe(TradeOffered.class, gui);
        events.subscribe(TradeCompleted.class, gui);
        events.subscribe(TradeCancelled.class, gui);
        events.subscribe(ItemListed.class, gui);
        events.subscribe(PriceDropped.class, gui);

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

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            installTheme(LIGHT);   // bileşenler oluşturulmadan önce
            new TakasApp().show();
        });
    }

    private void show() {
        frame = new JFrame("Takas Motoru");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        tabs = new JTabbedPane();
        tabs.setOpaque(true);
        tabs.addTab("Envanter", inventoryTab());
        tabs.addTab("Teklif Oluştur", createOfferTab());
        tabs.addTab("Teklifler", offersTab());
        tabs.addTab("Fiyat & İzleme", priceTab());
        tabs.addTab("Eşleşme", matchTab());

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tabs, notificationSection());
        split.setResizeWeight(0.68);
        split.setContinuousLayout(true);

        frame.add(header(), BorderLayout.NORTH);
        frame.add(split, BorderLayout.CENTER);

        refreshAll();
        frame.setSize(new Dimension(1120, 800));
        frame.setMinimumSize(new Dimension(900, 640));
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    // ===== Başlık şeridi ve tema geçişi =====
    private JComponent header() {
        JPanel header = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics g) {
                g.setColor(P.surface);
                g.fillRect(0, 0, getWidth(), getHeight());
            }
        };
        header.setOpaque(true);
        header.setBorder(new EmptyBorder(18, 24, 10, 24));

        JPanel titles = clear(new JPanel(new GridLayout(2, 1, 0, 2)));
        titles.add(new ThemedLabel("Takas Motoru", Font.BOLD, 22, false));
        titles.add(new ThemedLabel("Dijital Envanter, Takas ve Eşleştirme", Font.PLAIN, 12, true));

        themeButton = new ModernButton("Koyu Tema", Kind.SECONDARY);
        themeButton.addActionListener(e -> toggleTheme());

        header.add(titles, BorderLayout.WEST);
        header.add(centered(themeButton), BorderLayout.EAST);
        return header;
    }

    private void toggleTheme() {
        installTheme(P.dark ? LIGHT : DARK);
        SwingUtilities.updateComponentTreeUI(frame);     // tüm bileşenler yeni temayla anında yeniden kurulur
        for (JTable t : List.of(offerTable, priceTable, matchTable)) applyTableStyle(t);
        themeButton.setText(P.dark ? "Açık Tema" : "Koyu Tema");
        refreshAll();
        frame.repaint();
    }

    // ===== Bildirimler paneli =====
    private JComponent notificationSection() {
        notifications.setEditable(false);
        notifications.setBackground(LOG_BG);
        notifications.setForeground(GuiNotifier.TEXT);
        notifications.setFont(monoFont(12));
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

        JPanel section = new JPanel(new BorderLayout(0, 8));
        section.setBorder(new EmptyBorder(6, 16, 16, 16));
        section.add(row(new ThemedLabel("Bildirimler", Font.BOLD, 14, false),
                new ThemedLabel("Olaylar ve bildiricilerin (e-posta, WebSocket, uygulama içi) çıktıları", Font.PLAIN, 12, true)),
                BorderLayout.NORTH);
        section.add(box, BorderLayout.CENTER);
        section.setMinimumSize(new Dimension(0, 120));
        return section;
    }

    // ===== 1. Envanter =====
    private JComponent inventoryTab() {
        userCards.setOpaque(false);
        ModernButton mark = new ModernButton("Seçili kullanıcıyı şüpheli işaretle", Kind.DANGER);
        mark.addActionListener(e -> {
            if (selectedUser == null) {
                info("Önce bir kullanıcı kartı seçin.", "Kullanıcı seçilmedi");
                return;
            }
            run(() -> markSuspicious(selectedUser));
        });

        JPanel top = clear(new JPanel(new BorderLayout(0, 16)));
        top.add(userCards, BorderLayout.NORTH);
        top.add(row(mark, new ThemedLabel("Kullanıcı seçmek için karta tıklayın.", Font.PLAIN, 12, true)),
                BorderLayout.CENTER);
        JPanel panel = clear(new JPanel(new BorderLayout()));
        panel.add(top, BorderLayout.NORTH);
        return page(panel);
    }

    private void refreshInventory() {
        userCards.removeAll();
        for (User u : users) userCards.add(userCard(u));
        userCards.revalidate();
        userCards.repaint();
    }

    private JComponent userCard(User u) {
        Inventory inv = inventories.get(u);
        Wallet w = wallets.get(u);

        Card card = new Card(new BorderLayout(0, 14));
        card.selected = u.equals(selectedUser);
        card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        card.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                selectedUser = u;
                refreshInventory();
            }
        });

        JPanel names = clear(new JPanel(new GridLayout(2, 1, 0, 2)));
        names.add(new ThemedLabel(u.username(), Font.BOLD, 18, false));
        names.add(new ThemedLabel("İtibar " + u.reputation(), Font.PLAIN, 12, true));
        JPanel head = clear(new JPanel(new BorderLayout()));
        head.add(names, BorderLayout.WEST);
        if (suspicious.contains(u)) head.add(centered(new Tag("ŞÜPHELİ", P.danger)), BorderLayout.EAST);

        JPanel stats = clear(new JPanel(new GridLayout(1, 3, 8, 0)));
        stats.add(stat("Bakiye", money(w.balance())));
        stats.add(stat("Bloke", money(w.held())));
        stats.add(stat("Kullanılabilir", money(w.available())));

        JPanel chips = clear(new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0)));
        if (inv.items().isEmpty()) {
            chips.add(new ThemedLabel("Eşya yok", Font.PLAIN, 12, true));
        }
        for (Item i : inv.items()) {
            String text = i.name() + " · " + i.rarity() + (inv.isLocked(i) ? " · kilitli" : "");
            chips.add(new Tag(text, rarityColor(i.rarity())));
            chips.add(Box.createHorizontalStrut(6));
        }

        card.add(head, BorderLayout.NORTH);
        card.add(stats, BorderLayout.CENTER);
        card.add(field("Eşyalar", chips), BorderLayout.SOUTH);
        return card;
    }

    private static JComponent stat(String caption, String value) {
        JPanel p = clear(new JPanel(new GridLayout(2, 1, 0, 2)));
        p.add(new ThemedLabel(caption, Font.PLAIN, 12, true));
        p.add(new ThemedLabel(value, Font.BOLD, 15, false));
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

        ModernButton send = new ModernButton("Teklif Gönder", Kind.PRIMARY);
        send.addActionListener(e -> run(() -> {
            TradeOffer offer = coordinator.createTrade(
                    (User) proposerBox.getSelectedItem(), (User) counterpartyBox.getSelectedItem(),
                    offeredList.getSelectedValuesList(), requestedList.getSelectedValuesList(), money(balance));
            offers.add(offer);
            tabs.setSelectedIndex(2);
            SwingUtilities.invokeLater(() -> offerTable.setRowSelectionInterval(offers.size() - 1, offers.size() - 1));
        }));

        JPanel form = clear(new JPanel(new BorderLayout(0, 16)));
        form.add(grid(16, field("Teklif eden", proposerBox), field("Karşı taraf", counterpartyBox)), BorderLayout.NORTH);
        form.add(grid(16, field("Verilen eşyalar (teklif edenin envanteri)", new JScrollPane(offeredList)),
                field("İstenen eşyalar (karşı tarafın envanteri)", new JScrollPane(requestedList))), BorderLayout.CENTER);
        form.add(row(field("Teklif edenin ekleyeceği bakiye (TRY)", balance), send), BorderLayout.SOUTH);
        return page(card("Yeni Teklif", "Eşyaları seçin; birden fazla seçim için Ctrl tuşunu kullanın.", form));
    }

    private void refreshCreateLists() {
        fill(offeredModel, itemsOf((User) proposerBox.getSelectedItem()));
        fill(requestedModel, itemsOf((User) counterpartyBox.getSelectedItem()));
    }

    // ===== 3. Teklifler =====
    private JComponent offersTab() {
        offerTable.getColumnModel().getColumn(7).setCellRenderer(new BadgeRenderer());

        ModernButton accept = new ModernButton("Kabul Et", Kind.PRIMARY);
        ModernButton counter = new ModernButton("Karşı Teklif", Kind.SECONDARY);
        ModernButton reject = new ModernButton("Reddet", Kind.DANGER);
        ModernButton cancel = new ModernButton("İptal Et", Kind.SECONDARY);
        accept.addActionListener(e -> withSelected(o -> run(() -> coordinator.acceptTrade(o.id()))));
        reject.addActionListener(e -> withSelected(o -> run(() -> coordinator.rejectTrade(o.id()))));
        cancel.addActionListener(e -> withSelected(o -> run(() -> coordinator.cancelTrade(o.id()))));
        counter.addActionListener(e -> withSelected(this::counterOffer));

        JPanel content = clear(new JPanel(new BorderLayout(0, 14)));
        content.add(tableScroll(offerTable), BorderLayout.CENTER);
        content.add(row(accept, counter, reject, cancel), BorderLayout.SOUTH);
        return page(card("Teklifler", "Bir teklif seçip işlem yapın. Geçersiz geçişlerde State kalıbı hata verir.", content));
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
        panel.add(row(field(c.proposer().username() + " ekleyeceği bakiye (TRY)", balance)), BorderLayout.SOUTH);
        panel.setPreferredSize(new Dimension(560, 270));

        int answer = JOptionPane.showConfirmDialog(frame, panel, "Karşı Teklif – #" + shortId(offer),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (answer == JOptionPane.OK_OPTION) {
            run(() -> coordinator.counterTrade(offer.id(), give.getSelectedValuesList(),
                    want.getSelectedValuesList(), money(balance)));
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
        ModernButton update = new ModernButton("Fiyatı Güncelle", Kind.PRIMARY);
        update.addActionListener(e -> run(() -> {
            Item item = (Item) priceItem.getSelectedItem();
            Money price = money(newPrice);
            priceTracker.updatePrice(item, price);
            lastPrices.put(item, price);
        }));

        JPanel forms = grid(16,
                card("İzleme Listesi", "Kullanıcı, izlediği eşyanın fiyatı düşünce bildirim alır.",
                        row(field("Kullanıcı", watcher), field("Eşya", watchItem), addWatch)),
                card("Fiyat Güncelle", "Fiyat düşerse PriceDropped olayı yayınlanır.",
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
            priceModel.addRow(new Object[]{i.name(), i.rarity(), money(i.marketValue()),
                    money(lastPrices.getOrDefault(i, i.marketValue())), watchers.isEmpty() ? "-" : watchers});
        }
    }

    // ===== 5. Eşleşme =====
    private JComponent matchTab() {
        matchTable.getColumnModel().getColumn(5).setCellRenderer(new BadgeRenderer());
        matchTable.getColumnModel().getColumn(6).setCellRenderer(new ScoreRenderer());

        JComboBox<Rarity> rarity = new JComboBox<>(Rarity.values());
        rarity.setSelectedItem(Rarity.EPIC);
        JSpinner min = moneySpinner(50);
        JSpinner max = moneySpinner(120);
        ThemedLabel summary = new ThemedLabel(" ", Font.PLAIN, 12, true);
        ModernButton suggest = new ModernButton("Öner", Kind.PRIMARY);
        suggest.addActionListener(e -> run(() -> {
            List<TradeOffer> open = offers.stream()
                    .filter(o -> o.state() instanceof OfferedState || o.state() instanceof CounterOfferedState)
                    .collect(Collectors.toList());
            MatchCriteria criteria = new MatchCriteria((Rarity) rarity.getSelectedItem(), money(min), money(max));
            List<MatchScore> result = matchmaking.suggest(criteria, open, open.size());
            matchModel.setRowCount(0);
            int rank = 1;
            for (MatchScore s : result) {
                TradeContract c = s.offer().contract();
                matchModel.addRow(new Object[]{rank++, shortId(s.offer()), c.proposer().username(),
                        names(c.offeredItems()), names(c.requestedItems()), s.offer().stateName(), s.score()});
            }
            summary.setText(open.size() + " açık teklif değerlendirildi, " + result.size()
                    + " öneri (eşik " + String.format("%.2f", MATCH_THRESHOLD) + ")");
        }));

        JPanel panel = clear(new JPanel(new BorderLayout(0, 16)));
        panel.add(card("Eşleşme Ölçütleri", "Açık teklifler nadirlik, fiyat yakınlığı ve itibara göre puanlanır.",
                row(field("En az nadirlik", rarity), field("En düşük fiyat (TRY)", min),
                        field("En yüksek fiyat (TRY)", max), suggest, summary)), BorderLayout.NORTH);
        panel.add(card("Öneriler", null, tableScroll(matchTable)), BorderLayout.CENTER);
        return page(panel);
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
        refreshInventory();
        refreshCreateLists();
        refreshOffers();
        refreshPrices();
    }

    private List<Item> itemsOf(User user) {
        return user == null ? List.of() : List.copyOf(inventories.get(user).items());
    }

    private static void fill(DefaultListModel<Item> model, List<Item> items) {
        model.clear();
        items.forEach(model::addElement);
    }

    private static void preselect(JList<Item> list, DefaultListModel<Item> model, List<Item> selected) {
        List<Integer> indices = new ArrayList<>();
        for (int i = 0; i < model.size(); i++) {
            if (selected.contains(model.get(i))) indices.add(i);
        }
        list.setSelectedIndices(indices.stream().mapToInt(Integer::intValue).toArray());
    }

    private static JList<Item> itemList(DefaultListModel<Item> model) {
        JList<Item> list = new JList<>(model);
        list.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        list.setCellRenderer(renderer(TakasApp::itemLabel));
        list.setVisibleRowCount(5);
        return list;
    }

    private JComboBox<Item> itemBox() {
        JComboBox<Item> box = new JComboBox<>(allItems.toArray(new Item[0]));
        box.setRenderer(renderer(TakasApp::itemLabel));
        return box;
    }

    private static String itemLabel(Item i) {
        return i.name() + " (" + i.rarity() + ", " + money(i.marketValue()) + ")";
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
        p.setBorder(new EmptyBorder(16, 16, 8, 16));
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
        JPanel p = clear(new JPanel(new BorderLayout(0, 6)));
        p.add(new ThemedLabel(caption, Font.PLAIN, 12, true), BorderLayout.NORTH);
        p.add(c, BorderLayout.CENTER);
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
            0x6B7280, 0x2563EB, 0x1D4ED8, 0xDC2626, 0xFDECEC, 0xFAD4D4, 0xDBEAFE);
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
                sel = res(p.selection), accent = res(p.accent);
        FontUIResource regular = new FontUIResource(UI_FONT, Font.PLAIN, 13);
        FontUIResource bold = new FontUIResource(UI_FONT, Font.BOLD, 13);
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
            "TabbedPane.font", bold, "TabbedPane.background", surface,
            "TabbedPane.foreground", muted, "TabbedPane.selectedForeground", accent,
            "SplitPane.background", bg, "SplitPane.border", none, "SplitPaneDivider.border", none, "SplitPane.dividerSize", 6,
            "ToolTip.background", surface, "ToolTip.foreground", text, "ToolTip.border", line,
            "TabbedPaneUI", ModernTabsUI.class.getName(), ModernTabsUI.class.getName(), ModernTabsUI.class,
            "ScrollBarUI", ThinScrollBarUI.class.getName(), ThinScrollBarUI.class.getName(), ThinScrollBarUI.class,
            "ComboBoxUI", FlatComboUI.class.getName(), FlatComboUI.class.getName(), FlatComboUI.class,
            "SpinnerUI", FlatSpinnerUI.class.getName(), FlatSpinnerUI.class.getName(), FlatSpinnerUI.class,
            "SplitPaneUI", "javax.swing.plaf.basic.BasicSplitPaneUI",
        };
        for (int i = 0; i < defaults.length; i += 2) UIManager.put(defaults[i], defaults[i + 1]);
    }

    /** Metal'in 3B gölgelerini paletten gelen düz renklerle değiştirir; yazı tipi Segoe UI 13. */
    private static final class FlatMetalTheme extends DefaultMetalTheme {
        private final Palette p;
        private final FontUIResource font = new FontUIResource(UI_FONT, Font.PLAIN, 13);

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

    /** Sekmeler: arka plansız, seçili sekmenin altında mavi çizgi. */
    public static final class ModernTabsUI extends BasicTabbedPaneUI {
        public static ComponentUI createUI(JComponent c) { return new ModernTabsUI(); }

        @Override protected void installDefaults() {
            super.installDefaults();
            tabInsets = new Insets(10, 16, 10, 16);
            selectedTabPadInsets = new Insets(0, 0, 0, 0);
            tabAreaInsets = new Insets(0, 16, 0, 16);
            contentBorderInsets = new Insets(1, 0, 0, 0);
        }

        @Override protected void paintTabBackground(Graphics g, int placement, int index,
                                                    int x, int y, int w, int h, boolean selected) { }

        @Override protected void paintTabBorder(Graphics g, int placement, int index,
                                                int x, int y, int w, int h, boolean selected) {
            if (selected) {
                g.setColor(P.accent);
                g.fillRect(x + 8, y + h - 3, w - 16, 3);
            }
        }

        @Override protected void paintContentBorder(Graphics g, int placement, int selectedIndex) {
            int y = tabPane.getInsets().top + calculateTabAreaHeight(placement, runCount, maxTabHeight);
            g.setColor(P.border);
            g.fillRect(0, y, tabPane.getWidth(), 1);
        }

        @Override protected void paintFocusIndicator(Graphics g, int placement, Rectangle[] rects, int index,
                                                     Rectangle iconRect, Rectangle textRect, boolean selected) { }

        @Override protected int getTabLabelShiftX(int placement, int index, boolean selected) { return 0; }

        @Override protected int getTabLabelShiftY(int placement, int index, boolean selected) { return 0; }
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

    /** Satır yüksekliği 30, ızgara yok. Tema değişiminden sonra tekrar uygulanır. */
    private static void applyTableStyle(JTable t) {
        t.setRowHeight(30);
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
            d.height = 36;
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
            int h = 22, w = fm.stringWidth(badge) + 30, x = 12, y = (getHeight() - h) / 2;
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
            int pad = 12, label = 44, bar = Math.max(20, getWidth() - 2 * pad - label), h = 8;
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
    private static Font font(int style, int size) { return new Font(UI_FONT, style, size); }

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

    private static Color rarityColor(Rarity r) {
        return switch (r) {
            case COMMON -> new Color(0x6B7280);
            case RARE -> new Color(0x2563EB);
            case EPIC -> new Color(0x7C3AED);
            case LEGENDARY -> new Color(0xD97706);
        };
    }
}
