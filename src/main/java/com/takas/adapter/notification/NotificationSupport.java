package com.takas.adapter.notification;

import com.takas.application.notification.Watchlist;
import com.takas.domain.event.DomainEvent;
import com.takas.domain.event.ItemListed;
import com.takas.domain.event.PriceDropped;
import com.takas.domain.event.TradeCancelled;
import com.takas.domain.event.TradeCompleted;
import com.takas.domain.event.TradeOffered;
import com.takas.domain.model.Money;
import com.takas.domain.model.User;
import com.takas.domain.trade.TradeOffer;
import java.util.LinkedHashSet;
import java.util.Set;

/** Üç bildiricinin ortak mantığı: alıcıları bul + mesaj metnini üret. (Görev 3 – Bera) */
final class NotificationSupport {
    private NotificationSupport() { }

    static void dispatch(DomainEvent event, Watchlist watchlist, String prefix) {
        String body = describe(event);
        if (body == null) return; // bu bildiricinin ilgilenmediği olay tipi
        for (User user : recipients(event, watchlist)) {
            System.out.println(prefix + " " + user.username() + ": " + body);
        }
    }

    private static Set<User> recipients(DomainEvent event, Watchlist watchlist) {
        if (event instanceof PriceDropped e) return watchlist.watchersOf(e.item());
        if (event instanceof ItemListed e)   return watchlist.watchersOf(e.item());
        if (event instanceof TradeOffered e)   return parties(e.offer());
        if (event instanceof TradeCompleted e) return parties(e.offer());
        if (event instanceof TradeCancelled e) return parties(e.offer());
        return Set.of();
    }

    private static Set<User> parties(TradeOffer offer) {
        Set<User> result = new LinkedHashSet<>();
        result.add(offer.contract().proposer());
        result.add(offer.contract().counterparty());
        return result;
    }

    private static String describe(DomainEvent event) {
        if (event instanceof PriceDropped e) {
            return e.item().name() + " " + amount(e.oldPrice()) + " → " + amount(e.newPrice()) + " " + e.newPrice().currency();
        }
        if (event instanceof ItemListed e) {
            return e.item().name() + " satışa çıktı (satıcı: " + e.owner().username() + ")";
        }
        if (event instanceof TradeOffered e) {
            return "Yeni takas teklifi (" + route(e.offer()) + ")";
        }
        if (event instanceof TradeCompleted e) {
            return "Takas tamamlandı (" + route(e.offer()) + ")";
        }
        if (event instanceof TradeCancelled e) {
            return "Takas iptal edildi (" + route(e.offer()) + "): " + e.reason();
        }
        return null;
    }

    private static String route(TradeOffer offer) {
        return offer.contract().proposer().username() + " → " + offer.contract().counterparty().username();
    }

    private static String amount(Money m) {
        return m.amount().stripTrailingZeros().toPlainString();
    }
}
