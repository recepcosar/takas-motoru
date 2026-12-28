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
| CommissionRule | Komisyon kuralı | `<<Strategy>>` · `calculate(contract): Money` · alt sınıflar: PercentageCommission (rate), FixedCommission (amount) |
| Condition | Takas şartı | `<<Strategy>>` · `isSatisfiedBy(contract): boolean`, `failureReason(): String` · alt sınıflar: ExpiryCondition (expiresAt), MinRarityCondition (minRarity) |
| IllegalTransitionException | Geçersiz durum geçişi hatası | |
| InvalidContractException | Geçersiz sözleşme hatası | |

TradeOffer metotları: `submit()`, `counter(TradeContract)`, `accept()`, `reject()`, `complete()`, `cancel()`

TradeContract alanları: proposer, counterparty, offeredItems, requestedItems, balance, commissionRule, conditions

TradeContract hesap metotları: `commission(): Money` (seçilen CommissionRule ile), `unmetCondition(): Optional<Condition>` (sağlanmayan ilk şart; hepsi tamamsa boş)

TradeContractBuilder metotları: `proposer(user)`, `counterparty(user)`, `offerItem(item)`, `requestItem(item)`, `balance(money)`, `commissionRule(rule)`, `condition(c)`, `build()`
(Metot tek eşya ekleyen fiil: `offerItem`; alan çoğul: `offeredItems`.)

`build()` doğrulamaları → InvalidContractException: boş takas (eşya ve bakiye yok), kendine takas (proposer == counterparty).
Eşya sahipliği kontrolü domain'de DEĞİL: TradeCoordinator `build()`'den önce `InventoryPort.owns()` ile yapar.

## Durum geçişleri
| Mevcut | Metot | Yeni |
|---|---|---|
| Draft | submit() | Offered |
| Draft | cancel() | Cancelled |
| Offered | counter() | CounterOffered |
| Offered | accept() | ItemsLocked |
| Offered | reject() / süre doldu / şart tutmuyor | Cancelled |
| CounterOffered | counter() | CounterOffered |
| CounterOffered | accept() | ItemsLocked |
| CounterOffered | reject() / süre doldu / şart tutmuyor | Cancelled |
| ItemsLocked | complete() [güvenlik onayı] | Completed |
| ItemsLocked | cancel() [güvenlik reddi / yetersiz bakiye] | Cancelled (kilitler açılır) |
| Completed, Cancelled | – | son durum |

## Port'lar (`application/port`, 🔒)
| İsim | Metotlar |
|---|---|
| InventoryPort | owns(user, item), lockItems(owner, items), unlockItems(owner, items), transferItems(from, to, items) |
| WalletPort | hold(user, money), release(user, money), transfer(from, to, money) |
| SecurityPort | verify(user, tradeOffer) → boolean |
| TradeRepository | save(tradeOffer), findById(id) |
| EventPublisher | publish(event), subscribe(eventType, subscriber) |
| EventSubscriber | onEvent(event) |

## Koordinasyon (Furkan)
| İsim | Kalıp rolü |
|---|---|
| TradeCoordinator | `<<Mediator>>` (Builder diyagramında `<<Client>>`) · metotlar: `createTrade(proposer, counterparty, offeredItems, requestedItems, balance): TradeOffer` (ek olarak `commissionRule, conditions` alan hali var), `counterTrade(offerId, offeredItems, requestedItems, balance)`, `acceptTrade(offerId)`, `rejectTrade(offerId)`, `cancelTrade(offerId)`, `expireTrade(offerId)` · `PLATFORM`: komisyonun yattığı hesap |
| InventoryPort, WalletPort, SecurityPort | `<<Colleague>>` |
| InMemoryInventoryAdapter, InMemoryWalletAdapter, FakeSecurityAdapter | `<<ConcreteColleague>>` (`adapter/persistence`, `adapter/security`) |
| InMemoryTradeRepository | TradeRepository uygulaması (`adapter/persistence`) |
| Main | `<<composition root>>`: nesneleri oluşturur, birbirine bağlar, demo senaryosunu çalıştırır |
| TakasApp | `<<composition root>>` (`adapter/ui`): masaüstü arayüz, Main gibi nesneleri oluşturup bağlar |
| GuiNotifier | `<<ConcreteObserver>>` (`adapter/ui`): olayları arayüzdeki bildirim paneline yazar |
| NotificationSupport | `adapter/notification` içinde paket-içi yardımcı: üç bildiricinin ortak alıcı bulma ve mesaj kodu |

acceptTrade sırası (02-sequence-accept): findById → owns (false → reject) → unmetCondition (dolu → reject) → accept → lockItems → hold (bakiye + komisyon; başarısız → unlockItems, cancel) → verify (true → transferItems, transfer, komisyon varsa PLATFORM'a transfer, complete / false → unlockItems, release, cancel) → save → publish

## Olaylar ve Bildirim (Bera)
| İsim | Kalıp rolü / Not |
|---|---|
| DomainEvent | tüm event'lerin üst tipi |
| PriceDropped, ItemListed, TradeOffered, TradeCompleted, TradeCancelled | event'ler |
| InMemoryEventPublisher | `<<ConcreteSubject>>` |
| EmailNotifier, WebSocketNotifier, InAppNotifier | `<<ConcreteObserver>>` |
| Watchlist | kullanıcının izlediği eşyalar · `add(user, item)`, `watchersOf(item): Set<User>` |
| PriceTracker | fiyatı izler · `updatePrice(item, newPrice)`; fiyat düştüyse PriceDropped yayınlar |

## Eşleştirme (Bera)
| İsim | Kalıp rolü |
|---|---|
| MatchmakingService | `<<Context>>` (Strategy) · `suggest(criteria, candidates, limit): List<MatchScore>` (adaylar dışarıdan verilir; TradeRepository'de listeleme yok) |
| MatchScorer | `<<Strategy>>` · `score(offer, criteria): double`, `weight(): double` |
| RarityScorer, PriceProximityScorer, ReputationScorer | `<<ConcreteStrategy>>` |
| MatchCriteria | değer nesnesi: wantedRarity, minPrice, maxPrice |
| MatchScore | değer nesnesi: offer, score |
