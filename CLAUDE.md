# Takas Motoru – Claude için kurallar

Yazılım Tasarım Mimarisi dersi projesi. Öncelik UML diyagramları, kod sadece prototip.
Java 17 · Maven · paket `com.takas` · diyagramlar PlantUML (`docs/diagrams/<isim>/`)
Mimari: Hexagonal (domain → application → adapter; bağımlılık hep içe doğru) + Event-Driven.
Ayrıntılar: `docs/plan.md` · İsimler: `docs/sozluk.md`

## Kim kimdir
Kullanıcı mesajın başında kim olduğunu yazar ("Ben Furkan"). Yazmazsa önce sor.

| Kişi | Görev | Sadece bu klasörlerde değişiklik yapabilir |
|---|---|---|
| Recep | State + Builder | `domain/trade/`, `docs/diagrams/recep/` |
| Furkan | Mediator + Hexagonal | `application/coordinator/`, `adapter/persistence/`, `adapter/security/`, `Main.java`, `docs/diagrams/furkan/` |
| Bera | Observer + Eşleştirme | `domain/event/`, `application/notification/`, `application/matching/`, `adapter/notification/`, `docs/diagrams/bera/` |

## Kesin kurallar
1. Sadece konuşan kişinin klasörlerinde dosya oluştur veya değiştir. Başka klasör gerekiyorsa değiştirme; ne gerektiğini söyle, o kişiye sorulsun.
2. 🔒 ORTAK dosyalara dokunma: `domain/model/`, `application/port/`, `docs/sozluk.md`, `pom.xml`, `.gitignore`, `CLAUDE.md`, ve `TradeOffer`'ın public metot imzaları. Değişiklik gerekiyorsa öner, ekip PR ile karar verir.
3. `domain/` içinde framework, veritabanı veya dış kütüphane import'u yok.
4. Sınıf, metot ve olay isimleri `docs/sozluk.md` ile birebir aynı. Yeni isim gerekiyorsa önce söyle.
5. State kalıbı `enum` + `switch` ile değil, her durum ayrı sınıf olarak yazılır.
6. Mediator (TradeCoordinator) iş kuralı içermez, sadece koordine eder.
7. Diyagramlarda sınıfların yanına GoF rolünü stereotype olarak yaz: `<<Context>>`, `<<ConcreteState>>`, `<<Mediator>>`, `<<Observer>>` vb.
8. Kod ve diyagram tutarlı olmalı: sequence diyagramındaki her mesaj, class diyagramındaki bir metoda karşılık gelir.

## Üslup
Kısa ve doğrudan cevap ver. Türkçe yaz. Sorulmadıkça uzun açıklama yapma, tüm dosyayı tekrar basma; sadece değişen kısmı göster.
