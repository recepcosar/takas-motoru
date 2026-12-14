package com.takas.application.notification;

import com.takas.domain.model.Item;
import com.takas.domain.model.User;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Kullanıcıların izlediği eşyalar. Bildiricilerin alıcı bulmasında kullanılır. (Görev 3 – Bera) */
public class Watchlist {
    private final Map<User, Set<Item>> watchedItems = new LinkedHashMap<>();

    public void add(User user, Item item) {
        if (user == null || item == null) throw new IllegalArgumentException("Kullanıcı ve eşya boş olamaz");
        watchedItems.computeIfAbsent(user, k -> new HashSet<>()).add(item);
    }

    public Set<User> watchersOf(Item item) {
        Set<User> result = new LinkedHashSet<>();
        for (Map.Entry<User, Set<Item>> e : watchedItems.entrySet()) {
            if (e.getValue().contains(item)) result.add(e.getKey());
        }
        return result;
    }
}
