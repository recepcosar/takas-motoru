# Takas Motoru – Ekip Planı

Proje: Dijital Envanter, Takas ve Eşleştirme Motoru (Yazılım Tasarım Mimarisi dersi)
Öncelik: UML diyagramları (sunumda sunulacak). Kod sadece prototip.
Dil: Java · Diyagram aracı: PlantUML · Paket: `com.takas`
Mimari: Hexagonal (Ports & Adapters) + Event-Driven

## Görevler

| Görev | Sahibi | Kalıp | Diyagramlar |
|---|---|---|---|
| 1. Takas Çekirdeği | Recep | State + Builder | Domain Class, State Machine, State kalıbı, Builder kalıbı |
| 2. Koordinasyon ve Mimari | Furkan | Mediator + Hexagonal | Mediator kalıbı, Sequence (takas kabulü), Component (Hexagonal) |
| 3. Olaylar ve Eşleştirme | Bera | Observer (+ Strategy) | Use Case, Observer kalıbı, Sequence (fiyat düşüşü), Activity (eşleştirme) |
| 4. Ortak Temel ve Entegrasyon | Üçü | – | Sunum + demo |

### Görev 1 – Recep
- Diyagramlar (`docs/diagrams/recep/`): `01-domain-class.puml` (İLK BU BİTER), `02-state-machine.puml`, `03-state-pattern.puml`, `04-builder-pattern.puml`
- Kod (`domain/trade/`): TradeState + 6 durum sınıfı, TradeOffer, TradeContract, TradeContractBuilder, IllegalTransitionException, InvalidContractException
- Sunum: State ve Builder, "if-else yerine neden State?"

### Görev 2 – Furkan
- Diyagramlar (`docs/diagrams/furkan/`): `01-mediator-pattern.puml`, `02-sequence-accept.puml` (güvenlik reddi için `alt` bloğu ve geri alma dahil), `03-hexagonal-component.puml`
- Kod: `application/coordinator/TradeCoordinator`, `adapter/persistence/` (InMemory repository'ler), `adapter/security/FakeSecurityAdapter`, en sonda `Main.java`
- Sunum: Mimari genel bakış ve Mediator

### Görev 3 – Bera
- Diyagramlar (`docs/diagrams/bera/`): `01-use-case.puml`, `02-observer-pattern.puml`, `03-sequence-price-drop.puml`, `04-activity-matching.puml`
- Kod: `domain/event/`, `application/notification/` (InMemoryEventPublisher, Watchlist, PriceTracker), `adapter/notification/` (Email, WebSocket, InApp; konsola yazar), `application/matching/` (MatchScorer, scorer'lar, MatchmakingService)
- Sunum: Açılış ve Use Case, Observer, eşleştirme. Slaytları birleştirmek de Bera'nın işi.

### Görev 4 – Ortak (ilk gün, birlikte)
- 4a. Repo, .gitignore, main branch koruması → Recep
- 4b. Sözlük (`docs/sozluk.md`) → birlikte, Recep yazar
- 4c. 🔒 `domain/model` ve `application/port` arayüzleri → birlikte, Furkan yazar
- 4d. İskeletler: TradeOffer metotları boş gövdeli (`throw new UnsupportedOperationException()`) → Recep; event sınıfları boş → Bera
- 4e. Use Case taslağı → birlikte, Bera temize çeker

## Klasör sahipliği

```
docs/sozluk.md                 🔒 ORTAK
docs/diagrams/{recep,furkan,bera}/   kişiye ait
src/main/java/com/takas/
  domain/model/                🔒 ORTAK
  domain/trade/                Recep
  domain/event/                Bera
  application/port/            🔒 ORTAK
  application/coordinator/     Furkan
  application/matching/        Bera
  application/notification/    Bera
  adapter/persistence/         Furkan
  adapter/security/            Furkan
  adapter/notification/        Bera
  Main.java                    Furkan (sadece entegrasyonda)
```

## Çakışma önleme kuralları
1. Kimse başkasının klasöründe dosya değiştirmez. Bir şey gerekiyorsa sahibine yazar.
2. 🔒 dosyalar ilk günden sonra sadece PR + 2 onayla değişir. Önce gruba haber verilir.
3. `main` branch'ine doğrudan push yok. Her iş kendi branch'inde yapılır (`isim/konu`), PR ile girer.
4. `git add .` yok. Sadece kendi klasörü eklenir.
5. Her gün işe başlamadan: `git pull --rebase origin main`
6. PR inceleme sırası: Recep → Furkan inceler, Furkan → Bera inceler, Bera → Recep inceler.
7. İsimler her zaman `sozluk.md` ile aynı.

## Aşamalar
1. Ortak temel (Görev 4) → iskelet main'de ve derleniyor
2. Diyagramlar → önce Recep'in domain class diyagramı, sonra herkes kendi diyagramlarını çizer
3. Çapraz kontrol (birlikte, ~1 saat) → sequence'lardaki metotlar class diyagramında var mı, isimler sözlükle aynı mı
4. Prototip → herkes kendi klasörünü kodlar
5. Entegrasyon ve sunum → Furkan Main'i bağlar, Bera slaytları birleştirir, en az bir prova

## Demo senaryosu
Ali teklif verir → Ayşe karşı teklif verir → Ali kabul eder → eşyalar kilitlenir → takas tamamlanır → bildirim gelir.
Paralelde: bir eşyanın fiyatı düşer → onu izleyen kullanıcıya bildirim gider.
Hata demosu: tamamlanmış takası iptal etmeye çalış → IllegalTransitionException.
