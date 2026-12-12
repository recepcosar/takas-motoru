package com.takas.domain.model;

import java.util.*;

public class Inventory {
    private final User owner;
    private final Map<String, Item> items = new LinkedHashMap<>();
    private final Set<String> lockedItemIds = new HashSet<>();

    public Inventory(User owner) { this.owner = owner; }

    public User owner()                 { return owner; }
    public void add(Item item)          { items.put(item.id(), item); }
    public void remove(Item item)       { items.remove(item.id()); lockedItemIds.remove(item.id()); }
    public boolean contains(Item item)  { return items.containsKey(item.id()); }
    public boolean isLocked(Item item)  { return lockedItemIds.contains(item.id()); }
    public void lock(Item item)         { lockedItemIds.add(item.id()); }
    public void unlock(Item item)       { lockedItemIds.remove(item.id()); }
    public Collection<Item> items()     { return Collections.unmodifiableCollection(items.values()); }
}
