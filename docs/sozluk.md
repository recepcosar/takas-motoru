# Sözlük (🔒 ORTAK – değişiklik PR + 2 onayla)

Kodda ve diyagramlarda SADECE bu isimler kullanılır.

## Varlıklar (`domain/model`, 🔒)
| İsim | Türkçe | Not |
|---|---|---|
| User | Kullanıcı | id, username, reputation |
| Item | Eşya | id, name, rarity, marketValue |
| Rarity | Nadirlik | enum: COMMON, RARE, EPIC, LEGENDARY |
| Inventory | Envanter | bir kullanıcının eşyaları, kilitli eşyalar |
| Wallet | Cüzdan | bakiye, bloke tutar |
| Money | Tutar | amount, currency |

## Takas (`domain/trade`, Recep)
| İsim | Türkçe | Kalıp rolü |
|---|---|---|
| TradeOffer | Takas teklifi | `<<Context>>` (State) |
| TradeState | Takas durumu (arayüz) | `<<State>>` |
| DraftState | Taslak | `<<ConcreteState>>` |
| OfferedState | Teklif Edildi | `<<ConcreteState>>` |
| CounterOfferedState | Karşı Teklif | `<<ConcreteState>>` |
| ItemsLockedState | Eşya Kilitlendi | `<<ConcreteState>>` |
| CompletedState | Tamamlandı | `<<ConcreteState>>` |
| CancelledState | İptal Edildi | `<<ConcreteState>>` |
| TradeContract | Takas sözleşmesi | `<<Product>>` (Builder) |
| TradeContractBuilder | Sözleşme kurucu | `<<Builder>>` |
| CommissionRule | Komisyon kuralı | arayüz: PercentageCommission, FixedCommission |
| Condition | Takas şartı | arayüz: ExpiryCondition, MinRarityCondition |
| IllegalTransitionException | Geçersiz durum geçişi hatası | |
| InvalidContractException | Geçersiz sözleşme hatası | |

TradeOffer metotları: `submit()`, `counter(TradeContract)`, `accept()`, `reject()`, `complete()`, `cancel()`

TradeContract alanları: proposer, counterparty, offeredItems, requestedItems, balance, commissionRule, conditions

## Durum geçişleri
| Mevcut | Metot | Yeni |
|---|---|---|
| Draft | submit() | Offered |
| Draft | cancel() | Cancelled |
| Offered | counter() | CounterOffered |
| Offered | accept() | ItemsLocked |
| Offered | reject() / süre doldu | Cancelled |
| CounterOffered | counter() | CounterOffered |
| CounterOffered | accept() | ItemsLocked |
| CounterOffered | reject() / süre doldu | Cancelled |
| ItemsLocked | complete() [güvenlik onayı] | Completed |
| ItemsLocked | cancel() [güvenlik reddi] | Cancelled (kilitler açılır) |
| Completed, Cancelled | – | son durum |

## Port'lar (`application/port`, 🔒)
| İsim | Metotlar |
|---|---|
| InventoryPort | owns(user, item), lockItems(items), unlockItems(items), transferItems(from, to, items) |
| WalletPort | hold(user, money), release(user, money), transfer(from, to, money) |
| SecurityPort | verify(user, tradeOffer) → boolean |
| TradeRepository | save(tradeOffer), findById(id) |
| EventPublisher | publish(event), subscribe(eventType, subscriber) |
| EventSubscriber | onEvent(event) |

## Koordinasyon (Furkan)
| İsim | Kalıp rolü |
|---|---|
| TradeCoordinator | `<<Mediator>>` |
| InventoryPort, WalletPort, SecurityPort | `<<Colleague>>` |

## Olaylar ve Bildirim (Bera)
| İsim | Kalıp rolü / Not |
|---|---|
| DomainEvent | tüm event'lerin üst tipi |
| PriceDropped, ItemListed, TradeOffered, TradeCompleted, TradeCancelled | event'ler |
| InMemoryEventPublisher | `<<ConcreteSubject>>` |
| EmailNotifier, WebSocketNotifier, InAppNotifier | `<<ConcreteObserver>>` |
| Watchlist | kullanıcının izlediği eşyalar |
| PriceTracker | fiyatı izler, PriceDropped yayınlar |

## Eşleştirme (Bera)
| İsim | Kalıp rolü |
|---|---|
| MatchmakingService | `<<Context>>` (Strategy) |
| MatchScorer | `<<Strategy>>` |
| RarityScorer, PriceProximityScorer, ReputationScorer | `<<ConcreteStrategy>>` |
| MatchCriteria, MatchScore | değer nesneleri |
