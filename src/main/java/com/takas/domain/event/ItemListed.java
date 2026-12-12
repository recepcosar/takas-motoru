package com.takas.domain.event;

import com.takas.domain.model.Item;
import com.takas.domain.model.User;
import java.time.Instant;

public record ItemListed(Item item, User owner, Instant occurredAt) implements DomainEvent { }
