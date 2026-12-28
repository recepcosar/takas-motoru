package com.takas.adapter.ui;

import com.takas.application.port.EventSubscriber;
import com.takas.domain.event.DomainEvent;
import com.takas.domain.event.ItemListed;
import com.takas.domain.event.PriceDropped;
import com.takas.domain.event.TradeCancelled;
import com.takas.domain.event.TradeCompleted;
import com.takas.domain.event.TradeOffered;
import com.takas.domain.model.Item;
import com.takas.domain.model.Money;
import com.takas.domain.trade.TradeOffer;
import java.awt.Color;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;
import javax.swing.JTextPane;
import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

/**
 * Observer kalıbı – <<ConcreteObserver>> (Furkan, arayüz).
 * EventPublisher'a abone olur; gelen her olayı "Bildirimler" paneline zaman damgasıyla, kalın ve renkli yazar.
 */
public class GuiNotifier implements EventSubscriber {
    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());
    static final Color MUTED = new Color(0x6B7280);
    static final Color TEXT = new Color(0xD1D5DB);
    private static final Color DETAIL = new Color(0xF3F4F6);

    private final JTextPane output;

    public GuiNotifier(JTextPane output) { this.output = output; }

    @Override
    public void onEvent(DomainEvent event) {
        String time = "\n" + TIME.format(event.occurredAt()) + "  ";
        String type = event.getClass().getSimpleName();
        String detail = "\n" + describe(event) + "\n";
        Color color = colorOf(event);
        // Swing bileşenleri sadece Event Dispatch Thread üzerinde güncellenir.
        SwingUtilities.invokeLater(() -> {
            append(output, time, MUTED, false);
            append(output, type, color, true);
            append(output, detail, DETAIL, true);
        });
    }

    /** Panelin sonuna renkli metin ekler. Sadece EDT'den çağrılır. */
    static void append(JTextPane pane, String text, Color color, boolean bold) {
        SimpleAttributeSet style = new SimpleAttributeSet();
        StyleConstants.setForeground(style, color);
        StyleConstants.setBold(style, bold);
        StyledDocument doc = pane.getStyledDocument();
        try {
            doc.insertString(doc.getLength(), text, style);
        } catch (BadLocationException e) {
            throw new IllegalStateException(e);
        }
        pane.setCaretPosition(doc.getLength());
    }

    private static Color colorOf(DomainEvent event) {
        if (event instanceof TradeOffered) return new Color(0x60A5FA);
        if (event instanceof TradeCompleted) return new Color(0x4ADE80);
        if (event instanceof TradeCancelled) return new Color(0xF87171);
        if (event instanceof PriceDropped) return new Color(0xFBBF24);
        return new Color(0x94A3B8);
    }

    private static String describe(DomainEvent event) {
        if (event instanceof TradeOffered e) return route(e.offer()) + " [" + e.offer().stateName() + "]";
        if (event instanceof TradeCompleted e) {
            Money commission = e.offer().contract().commission();
            return route(e.offer()) + (commission.amount().signum() == 0 ? ""
                    : "\nKomisyon " + amount(commission) + " " + commission.currency() + " → Platform");
        }
        if (event instanceof TradeCancelled e) return route(e.offer()) + " – " + e.reason();
        if (event instanceof ItemListed e) return e.item().name() + " (sahibi: " + e.owner().username() + ")";
        if (event instanceof PriceDropped e) {
            return e.item().name() + " " + amount(e.oldPrice()) + " → " + amount(e.newPrice()) + " " + e.newPrice().currency();
        }
        return "";
    }

    private static String route(TradeOffer offer) {
        return "#" + offer.id().substring(0, 8) + " "
                + offer.contract().proposer().username() + " (" + items(offer.contract().offeredItems()) + ") ↔ "
                + offer.contract().counterparty().username() + " (" + items(offer.contract().requestedItems()) + ")";
    }

    private static String items(List<Item> items) {
        return items.isEmpty() ? "-" : items.stream().map(Item::name).collect(Collectors.joining(", "));
    }

    private static String amount(Money m) {
        return m.amount().stripTrailingZeros().toPlainString();
    }
}
