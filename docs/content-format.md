# Content format

Kartlar tek bir JSON dosyasında durur:
`shared/src/commonMain/composeResources/files/content/baseline.json`

İçinde ücretsiz kartlar var: her tip için Casual ve Hard kartları, bir de Spicy tadımlık kartları. Ücretli kartlar `content/paid.json` dosyasında durur (aşağıya bak).

## Format

```json
{
  "version": 1,
  "packs": [
    {
      "id": "truth-casual-base", "type": "TRUTH", "level": "CASUAL", "access": "FREE",
      "cards": [
        { "id": "truth-casual-001", "text": { "tr": "Bu odadaki kimin telefonuna bakmak isterdin?", "en": "Whose phone in this room would you most like to look through?" } }
      ]
    }
  ]
}
```

- `version`: Şimdilik her zaman `1`. Uygulama başka bir sürüm görürse dosyayı reddeder.
- **Paket** (`packs` içindeki her öğe): Tek bir kart tipi ve tek bir seviyedeki kartları bir arada tutar.
  - `type`: `TRUTH`, `DARE`, `PENALTY`, `MOST_LIKELY` veya `NEVER_HAVE_I_EVER`.
  - `level`: `CASUAL`, `HARD` veya `SPICY`.
  - `access`: paketi kimin oynayabileceğini belirler.
    - `FREE`: Herkes. Casual ve Hard paketlerin hepsi, bir de Spicy'nin tadımlık paketleri bu tiptedir.
    - `PLUS`: Sadece Clink+ sahipleri. Spicy'nin tamamı bu tiptedir.
    - `THEME`: Tema paketinin kartları. O temayı satın alan ya da Clink+ ile seçen kullanıcılar oynar.
  - `theme` (isteğe bağlı): Paketin ait olduğu temanın `id`'si. Temel seviyelerdeki paketlerde bu alan yazılmaz.
  - Aynı tip ve seviyede birden fazla paket olabilir. Uygulama bunların kartlarını birleştirir.
- **Kart**: `id` ve `text` alanlarından oluşur. `text` içinde dil kodu ile o dildeki metin eşleşir (`tr`, `en`).
- **Tema** (isteğe bağlı `themes` dizisi): Her tema şu alanlardan oluşur:
  - `id`
  - `name` ve `description`: dile göre metin
  - `icon`
  - `level`: temanın tonu. `SPICY` ise oyuncudan 18+ onayı istenir.
  - `types`: temanın paketlerinin kapsadığı kart tipleri
  - `sample`: dile göre metin (tr ve en zorunlu). Temanın kartlarından herkese gösterilebilecek bir cümle; mağazadaki destenin üst kartında görünür.
  - `cardCount`: temanın paketlerindeki toplam kart sayısı. Elle yazılmaz; content-import Firestore'a yazarken hesaplar.

  Bir temanın her paketi temanın `level` değerini taşır. Tema, bir oyunun ihtiyaç duyduğu bütün tipleri kapsıyorsa o oyunun seviye ekranında görünür:
  - Truth or Dare: TRUTH, DARE ve PENALTY
  - Spin the Bottle ve Cup Pong: PENALTY
  - Most Likely To: MOST_LIKELY ve PENALTY
  - Never Have I Ever: NEVER_HAVE_I_EVER

  `themes` dizisi doluysa, her paketin `theme` değeri bu dizideki temalardan biri olmalı.

## Ücretsiz ve ücretli kartlar

- **`baseline.json` uygulamanın içine gömülür.** Bu yüzden içinde sadece `FREE` paketler olur. Ücretli kartlar (`PLUS`, `THEME`) sadece Firestore'a gönderilen ayrı bir dosyada durur ve uygulamaya hiç girmez.
- **Spicy tadımlık paketleri** `<tip>-spicy-teaser` adını taşır ve `FREE`'dir. İçlerindeki kartlar sabittir, oyuncu her girişte aynı kartları görür.
- **Spicy'nin geri kalanı** `PLUS` paketlerdir.

## Kurallar

1. **Kart ID'leri hiç değişmez ve tekrar kullanılmaz.** Online oyunda telefonlar birbirine kartın metnini değil ID'sini gönderir. Bir kartı silersen, yeni bir karta onun ID'sini verme. Önerilen biçim: `<tip>-<seviye>-NNN`, örneğin `dare-hard-014`.
2. **Her kartın hem Türkçesi hem İngilizcesi olsun.** Telefon hangi dildeyse kart o dilde gösterilir. O dilde metin yoksa İngilizcesi, o da yoksa hangi dil varsa o gösterilir. Yine de testler her kartta iki dilin de olmasını şart koşar.
3. **İçki yok.** Kartlarda içmeye dair hiçbir kelime ya da görev olmaz. Kaybeden ya da kartı reddeden kişi içmez, **ceza** (Penalty) çeker. Testler `içki`, `alkol`, `sarhoş`, `bira`, `drink`, `shot`, `beer` gibi kelimeleri yakalar ve bunlardan biri geçerse başarısız olur.
4. **`MOST_LIKELY` kartları soru olur.** "Kim Daha Çok?" oyununda kullanılır: herkes aynı anda birini gösterir. Her kart "kim" ile doğal okunan tek bir soru olmalı ve hiçbir oyuncunun adını geçirmemeli. Ceza kartı yazmaya gerek yok, oyun mevcut `PENALTY` kartlarını kullanıyor.
4. **`NEVER_HAVE_I_EVER` kartları tam bir cümle olur.** "Ben Hiç…" oyununda ortadan çekilir. Türkçesi "Ben hiç …", İngilizcesi "Never have I ever …" ile başlar ve hiçbir oyuncunun adını geçirmez. Kartta ne yapılacağı yazmaz (kural 3): masada ne olacağına oyuncular karar verir. Önerilen ID biçimi: `never-<seviye>-NNN`.
5. **Seviyelerin tonu:**
   - **Casual:** Herkesle oynanabilir, eğlencelidir ama kimseyi utandırmaz.
   - **Hard:** Daha kişisel sorular ve daha zorlu cezalar içerir.
   - **Spicy:** Flörtöz ve cesurdur, yetişkinler içindir. Ama müstehcen değildir, sadece ima eder.
5. **Her tip ve seviye için en az 3 kart olsun.** Testler bunu kontrol eder.

## Kontrol

Dosyayı değiştirdikten sonra testleri çalıştır:

```
./gradlew :shared:testAndroidHostTest --tests "com.mehmetbozkurt.clink.content.*"
```

Testler şunları kontrol eder: format bozuk mu, metni olmayan ya da boş metinli kart var mı, aynı ID iki kez kullanılmış mı, her kartta TR ve EN metni var mı, her tip ve seviyede en az 3 kart var mı, içkiyle ilgili bir kelime geçiyor mu.

Uygulama da dosyayı okurken boş metinli kartları reddeder. Bu yüzden dosyayı değiştirdikten sonra testleri çalıştırmadan uygulamayı derleme: bozuk bir dosya uygulamanın açılışta kapanmasına yol açar.

## Firestore'a gönderme

Uygulama kartları Firestore'dan da indirir. Bu yüzden dosyayı değiştirince uygulamayı güncellemeden yeni kartları telefonlara ulaştırabilirsin:

```
./gradlew :tools:content-import:run
```

(Bu bilgisayarda PowerShell'den: `.\gradlew.bat :tools:content-import:run`.)

- Komut önce yukarıdaki testleri çalıştırır. Bir test başarısız olursa hiçbir şey gönderilmez.
- İki dosyayı birlikte okur: `baseline.json` (ücretsiz) ve `content/paid.json` (Spicy'nin tamamı ve tema paketleri, uygulamaya girmez).
- Önce kontrol eder. Bir sorun bulursa hiçbir şey göndermez. Kontrol ettikleri:
  - ücretsiz dosyada sadece `FREE` paket var mı,
  - tema paketinin seviyesi temasınınkiyle aynı mı,
  - temanın `types` listesi paketlerinin tipleriyle aynı mı,
  - aynı paket ya da kart ID'si iki kez kullanılmış mı.
- Her paketi `packs` koleksiyonuna yazar. Ücretli paketler buraya kartsız gider, kartları `packCards`'a yazılır. Temalar `themes`'e yazılır.
- Dosyalardan çıkardığın şeyleri Firestore'dan da siler. İçerik sürümünü bir artırır.
- Telefonlar yeni kartları **bir sonraki açılışta** indirir ve ondan sonraki açılışta kullanır. Böylece oyunun ortasında kartlar değişmez.
- Yönetici anahtarı `secrets/firebase-admin.json` dosyasında olmalı (bkz. `docs/firebase-setup.md`, adım 6). Bu dosya git'e girmez.
