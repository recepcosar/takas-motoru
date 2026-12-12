package com.takas.domain.event;

import java.time.Instant;

/** Tüm olayların üst tipi. (Görev 3 – Bera) */
public interface DomainEvent {
    Instant occurredAt();
}
