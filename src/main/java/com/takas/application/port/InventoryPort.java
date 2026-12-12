package com.takas.application.port;

import com.takas.domain.model.Item;
import com.takas.domain.model.User;
import java.util.List;

/** 🔒 ORTAK – Mediator'ın <<Colleague>>'ı. Uygulaması: Furkan (adapter/persistence). */
public interface InventoryPort {
    boolean owns(User user, Item item);
    void lockItems(User owner, List<Item> items);
    void unlockItems(User owner, List<Item> items);
    void transferItems(User from, User to, List<Item> items);
}
