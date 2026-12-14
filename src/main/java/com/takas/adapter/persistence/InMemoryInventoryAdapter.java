package com.takas.adapter.persistence;

import com.takas.application.port.InventoryPort;
import com.takas.domain.model.Inventory;
import com.takas.domain.model.Item;
import com.takas.domain.model.User;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** <<ConcreteColleague>> – InventoryPort'un bellek içi uygulaması (Görev 2 – Furkan). */
public class InMemoryInventoryAdapter implements InventoryPort {
    private final Map<String, Inventory> inventories = new HashMap<>();

    public void register(Inventory inventory) { inventories.put(inventory.owner().id(), inventory); }

    @Override public boolean owns(User user, Item item) {
        Inventory inv = inventories.get(user.id());
        return inv != null && inv.contains(item);
    }

    @Override public void lockItems(User owner, List<Item> items) {
        Inventory inv = inventoryOf(owner);
        items.forEach(inv::lock);
    }

    @Override public void unlockItems(User owner, List<Item> items) {
        Inventory inv = inventoryOf(owner);
        items.forEach(inv::unlock);
    }

    @Override public void transferItems(User from, User to, List<Item> items) {
        Inventory source = inventoryOf(from);
        Inventory target = inventoryOf(to);
        for (Item item : items) {
            source.remove(item);
            target.add(item);
        }
    }

    private Inventory inventoryOf(User user) {
        Inventory inv = inventories.get(user.id());
        if (inv == null) throw new IllegalArgumentException("Envanter bulunamadı: " + user.id());
        return inv;
    }
}
