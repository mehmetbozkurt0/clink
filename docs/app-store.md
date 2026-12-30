# App Store'a çıkış

Apple Developer üyeliği alındığı gün buradan başla. Kod hazır; kalan her şey Apple, Firebase ve RevenueCat
konsollarında yapılacak işler. Sıra önemli.

## 1. Üyelik ve kimlikler

1. https://developer.apple.com/programs adresinden üyeliği al (yıllık 99 $). Onay zaman alabilir.
2. **Account > Membership details**'teki 10 karakterlik **Team ID**'yi Claude'a yaz (gizli değil). Claude davet
   linklerinin site dosyasını (`apple-app-site-association`) ve Xcode'daki takım ayarını yazar.
3. **Certificates, Identifiers & Profiles > Identifiers**: `com.mehmetbozkurt.clink` için **Sign in with Apple** ve
   **Associated Domains** açık olmalı. Xcode'da takım seçilince bunları genelde kendisi açar.

## 2. Apple ile giriş (Firebase)

1. **Certificates, Identifiers & Profiles > Keys > +**: **Sign in with Apple** işaretli bir anahtar oluştur, `.p8`
   dosyasını indir. **Bir kez indirilebilir ve asla git'e girmez**; `secrets/` içinde sakla.
2. Firebase Console > **Authentication > Sign-in method > Apple**: aç; **Team ID**, **Key ID** ve `.p8` içeriğini
   gir. Bunlar olmazsa Apple ile giren biri hesabını silemez: uygulama önce Apple'daki izni kaldırır, kaldıramazsa
   hesabı silmez.
3. Kişisel e-postasını gizleyenlere Firebase'den mektup gidecekse **Services > Sign in with Apple for Email
   Communication**'a gönderen adresi ekle.

## 3. App Store Connect: uygulama

1. **Apps > + > New App**: platform iOS, bundle ID `com.mehmetbozkurt.clink`, SKU `clink`, ana dil İngilizce.
2. **Ad:** yalnız "Clink" dolu (29 Aralık 2026'da başka uygulamalar kullanıyordu). Önerilen: **Clink: Party Games**.
   Dikkat: "Clink: Party & Couples Game" adında benzer bir oyun da var; adı kesinleştirmeden bir marka araması yap.
3. **App Information > Apple ID** (yalnız rakam) sayfanın numarasıdır. Claude'a yaz; iki yere girer:
   - `MainViewController.kt` içindeki `APP_PAGE_URL`: `https://apps.apple.com/app/id<numara>`. Zorunlu güncelleme
     ekranı burayı açar. O zamana kadar `clink-game.com` açılır.
   - Yayın günü `hosting/public/site.js` içindeki `APP_STORE_URL`: sitedeki düğme canlanır.
4. **Agreements, Tax, and Banking**: ücretli uygulama sözleşmesi, vergi ve banka bilgileri. Bitmeden ürünler test
   ortamında bile gelmez.

Satın almalar için: [clink-plus-setup.md](clink-plus-setup.md), "App Store" bölümü.

## 4. Gizlilik cevapları (App Privacy)

"Do you collect data?" → **Yes**. Aşağıdakilerin hepsi için: amaç yalnız **App Functionality**, **Linked to the user:
Yes**, **Used for tracking: No**. `iosApp/iosApp/PrivacyInfo.xcprivacy` ve gizlilik sayfası aynı şeyi söyler; biri
değişirse üçü birlikte değişir.

| Apple'ın türü | Clink'te ne |
|---|---|
| Contact Info > Name | Google/Apple'dan gelen ad, seçilen görünen ad |
| Contact Info > Email Address | Google/Apple hesabının e-postası (Firebase Authentication) |
| Identifiers > User ID | Firebase hesap kimliği |
| Purchases > Purchase History | RevenueCat'teki satın almalar |
| User Content > Emails or Text Messages | Lobi sohbeti |
| User Content > Gameplay Content | Online oyunun hamleleri |
| User Content > Other User Content | Yazılan desteler, gönderilen bildirimler |

Privacy Policy URL: `https://clink-game.com/privacy`. Göndermeden önce sitenin güncel hâlini yükle:
`firebase deploy --only hosting`.

## 5. Yaş derecelendirmesi

Soruları kartlara bakarak sen cevaplarsın; Apple bunu senin beyanın sayar. Clink için öne çıkanlar:

- **User-Generated Content:** evet (desteler, adlar). **Messaging and Chat:** evet (lobi sohbeti).
- **Sexual Content or Nudity / Mature or Suggestive Themes:** Spicy kartları cinsel ve flörtöz içerik taşıyor. "None"
  deme.
- Çıkan derece 18+'dan düşükse elle **18+**'ya yükseltebilirsin. Spicy uygulama içinde 18+ olarak sunulduğu için en
  güvenli seçim bu. Karşılığı: 18 yaş altına kapalı olur.
- **Made for Kids:** hayır.

## 6. Mağaza metinleri

Sınırlar: ad ve alt başlık 30, anahtar kelimeler 100, tanıtım metni 170 karakter.

### English (ana dil)

- **Name:** Clink: Party Games
- **Subtitle:** Truth or Dare, Cup Pong & more
- **Keywords:** never have i ever,spin the bottle,most likely to,group,friends,couples,questions,dares,online
- **Promotional text:** Five party games on one phone or everyone's own. Pick a game, pick a level and start in seconds.

```
Clink is the party game app for everyone at the table.

FIVE GAMES
• Truth or Dare: draw a card, do it or take a penalty
• Spin the Bottle: whoever the bottle picks
• Cup Pong: aim, flick, land it
• Most Likely To: count to three and point
• Never Have I Ever: find out who has

ONE PHONE OR ONLINE
Pass one phone around the table, or open a room and let everyone join with a code from their own phone. iPhone and Android play together, and only the host needs an account.

PICK YOUR LEVEL
Casual for everyone, Hard for closer friends, Spicy for adults (18+).

CLINK+
Every Spicy card, 2 theme packs of your choice, your own decks, mixed decks, hidden cards and the night summary. Monthly, or once for life. Theme packs are also sold on their own.

The monthly plan renews every month until you cancel it in your App Store subscriptions, at least 24 hours before the period ends.

Every question and dare is optional. Skip what you don't like.

Terms: https://clink-game.com/terms
Privacy: https://clink-game.com/privacy
```

### Türkçe

- **Ad:** Clink: Parti Oyunları
- **Alt başlık:** Doğruluk Cesaret, Cup Pong
- **Anahtar kelimeler:** şişe çevirmece,ben hiç,kim daha çok,arkadaş,grup,çift,soru,görev,online,eğlence
- **Tanıtım metni:** Beş parti oyunu; tek telefonda ya da herkes kendi telefonunda. Oyunu seç, seviyeyi seç, hemen başla.

```
Clink, masadaki herkes için parti oyunu uygulaması.

BEŞ OYUN
• Doğruluk mu Cesaret mi: kart çek, yap ya da ceza çek
• Şişe Çevirmece: şişe kimi gösterirse
• Cup Pong: nişan al, fırlat, isabet ettir
• Kim Daha Çok?: üçe kadar say ve göster
• Ben Hiç…: kim yapmış, ortaya çıksın

TEK TELEFON YA DA ONLINE
Tek telefonu elden ele dolaştırın ya da oda açın, herkes kodla kendi telefonundan katılsın. iPhone ve Android birlikte oynar; yalnızca oyunu kuranın hesabı olur.

SEVİYENİ SEÇ
Herkes için Casual, yakın arkadaşlar için Hard, yetişkinler için Spicy (18+).

CLINK+
Tüm Spicy kartları, seçeceğin 2 tema paketi, kendi destelerin, karışık desteler, kart gizleme ve gecenin özeti. Aylık ya da bir kez ömür boyu. Tema paketleri tek tek de satılır.

Aylık plan, dönem bitmeden en az 24 saat önce App Store aboneliklerinden iptal edene kadar her ay yenilenir.

Her soru ve görev isteğe bağlı. İstemediğini geç.

Şartlar: https://clink-game.com/terms
Gizlilik: https://clink-game.com/privacy
```

### Deutsch

- **Name:** Clink: Partyspiele
- **Untertitel:** Wahrheit, Pflicht & Cup Pong
- **Schlüsselwörter:** flaschendrehen,ich hab noch nie,wer würde eher,freunde,gruppe,paare,fragen,online,spieleabend
- **Werbetext:** Fünf Partyspiele auf einem Handy oder auf allen. Spiel wählen, Level wählen und sofort loslegen.

```
Clink ist die Partyspiel-App für alle am Tisch.

FÜNF SPIELE
• Wahrheit oder Pflicht: Karte ziehen, machen oder Strafe nehmen
• Flaschendrehen: wen die Flasche trifft
• Cup Pong: zielen, werfen, treffen
• Wer würde eher?: bis drei zählen und zeigen
• Ich hab noch nie: findet heraus, wer schon

EIN HANDY ODER ONLINE
Gebt ein Handy herum, oder öffne einen Raum und alle treten per Code mit dem eigenen Handy bei. iPhone und Android spielen zusammen, und nur der Host braucht ein Konto.

WÄHLE DEIN LEVEL
Casual für alle, Hard für enge Freunde, Spicy für Erwachsene (ab 18).

CLINK+
Alle Spicy-Karten, 2 Themenpakete deiner Wahl, eigene Decks, gemischte Decks, ausgeblendete Karten und der Rückblick des Abends. Monatlich oder einmal lebenslang. Themenpakete gibt es auch einzeln.

Das Monatsabo verlängert sich jeden Monat, bis du es mindestens 24 Stunden vor Ablauf in deinen App-Store-Abos kündigst.

Jede Frage und jede Aufgabe ist freiwillig. Überspringt, was ihr nicht mögt.

Nutzungsbedingungen: https://clink-game.com/terms
Datenschutz: https://clink-game.com/privacy
```

### Italiano

- **Nome:** Clink: Giochi per feste
- **Sottotitolo:** Obbligo o Verità e Cup Pong
- **Parole chiave:** gioco della bottiglia,non ho mai,amici,gruppo,coppie,domande,sfide,online,serata,festa
- **Testo promozionale:** Cinque giochi per feste su un telefono o su quello di tutti. Scegli il gioco, scegli il livello e si parte.

```
Clink è l'app di giochi per feste per tutti al tavolo.

CINQUE GIOCHI
• Obbligo o Verità: pesca una carta, fallo o prendi una penitenza
• Gioco della Bottiglia: tocca a chi indica la bottiglia
• Cup Pong: mira, lancia, fai centro
• Chi è più probabile: conta fino a tre e indica
• Non ho mai: scoprite chi l'ha fatto

UN TELEFONO O ONLINE
Passatevi un telefono, oppure apri una stanza e tutti entrano con un codice dal proprio telefono. iPhone e Android giocano insieme e solo chi ospita ha bisogno di un account.

SCEGLI IL LIVELLO
Casual per tutti, Hard per gli amici più stretti, Spicy per adulti (18+).

CLINK+
Tutte le carte Spicy, 2 pacchetti a tema a tua scelta, i tuoi mazzi, mazzi mescolati, carte nascoste e il riepilogo della serata. Mensile, o una volta per sempre. I pacchetti a tema si vendono anche singolarmente.

Il piano mensile si rinnova ogni mese finché non lo annulli negli abbonamenti dell'App Store, almeno 24 ore prima della scadenza.

Ogni domanda e ogni sfida è facoltativa. Salta quello che non ti piace.

Termini: https://clink-game.com/terms
Privacy: https://clink-game.com/privacy
```

### Français

- **Nom :** Clink : jeux de soirée
- **Sous-titre :** Action ou Vérité et Cup Pong
- **Mots-clés :** jeu de la bouteille,je n'ai jamais,qui serait le plus,amis,groupe,couple,questions,défis,online
- **Texte promotionnel :** Cinq jeux de soirée sur un seul téléphone ou sur celui de chacun. Choisis un jeu, un niveau, et c'est parti.

```
Clink, c'est l'appli de jeux de soirée pour tout le monde autour de la table.

CINQ JEUX
• Action ou Vérité : pioche une carte, fais-le ou prends un gage
• Jeu de la Bouteille : celui que la bouteille désigne
• Cup Pong : vise, lance, marque
• Qui serait le plus… ? : comptez jusqu'à trois et désignez
• Je n'ai jamais : découvrez qui l'a fait

UN TÉLÉPHONE OU EN LIGNE
Faites passer un téléphone, ou ouvre une salle et chacun rejoint avec un code depuis son propre téléphone. iPhone et Android jouent ensemble, et seul l'hôte a besoin d'un compte.

CHOISIS TON NIVEAU
Casual pour tous, Hard pour les amis proches, Spicy pour les adultes (18+).

CLINK+
Toutes les cartes Spicy, 2 packs thématiques au choix, tes propres paquets, des paquets mélangés, des cartes masquées et le bilan de la soirée. Au mois, ou une seule fois à vie. Les packs thématiques se vendent aussi séparément.

L'abonnement mensuel se renouvelle chaque mois jusqu'à ce que tu le résilies dans tes abonnements App Store, au moins 24 heures avant la fin de la période.

Chaque question et chaque action est facultative. Passe ce qui ne te plaît pas.

Conditions : https://clink-game.com/terms
Confidentialité : https://clink-game.com/privacy
```

Kategori: **Games**, alt kategoriler **Party**/**Family** arasından **Party** (çıkmazsa **Casual**). Destek adresi:
`https://clink-game.com`. Sözleşme alanında Apple'ın standart sözleşmesini (EULA) bırak.

**Ekran görüntüleri:** hazır, 5 dilde altışar tane: `docs/app-store-screenshots/` (6,9 inç iPhone, 1320 × 2868; Apple
küçük ekranlara kendisi uyarlar). Her dilin sayfasına kendi klasörünü yükle. Ekranlar değişirse yenilenmeli.

## 7. İnceleme notları

Deneme hesabı: yeni bir Gmail aç, uygulamada bir kez giriş yap, sonra `clink-plus-setup.md` 8. bölümdeki gibi `plus`
hakkını ver. Hesabı ve şifreyi yalnız App Store Connect'in **App Review Information** alanına yaz, bu dosyaya yazma.
O hesapta iki adımlı doğrulama kapalı olmalı; Google yeni cihazdan girişte yine de doğrulama isteyebilir, bu yüzden
göndermeden önce başka bir telefonda dene.

**Notes** alanına:

```
Clink is a party game app. Five games work on one phone; the same games can be played online in a room.

SIGN IN: hosting needs an account (Google or Apple). The test account above already has Clink+ (all paid content). Joining a room needs no account.

TRY IT ALONE: Play > Truth or Dare > With friends > type any two names > Casual.
ONLINE: Play > any game > Online > a level opens a room with a 6-character code. On a second phone: "Join with a code".

USER-GENERATED CONTENT
- Before anything the user writes is shared online, they accept rules that forbid abusive content.
- Chat and names exist only inside a room, which needs its code to enter.
- Report and block: the flag next to a player's name, message or typed answer. Blocking hides that player's messages at once.
- Decks written by users stay private. They can be played online only after we have read and approved them, and any change needs a new approval. Players can report a card with the flag on it.
- We review every report and can close accounts and take decks out of online play.

ADULT CONTENT: the Spicy level asks the user to confirm they are 18 or over.

ACCOUNT DELETION: Settings > Delete my account. It asks for a fresh sign-in, then removes the profile, decks and account, and revokes the Sign in with Apple token.

PURCHASES: Clink+ monthly (auto-renewing), Clink+ lifetime and theme packs (non-consumable). Restore is in the store and in Settings.
```

## 8. Sürüm yükleme

1. `local.properties`'e `revenuecat.iosApiKey=appl_...` ekle. Anahtar yoksa arşiv bilerek hata verir, çünkü o sürüm
   hiçbir şey satamaz.
2. Xcode'da `iosApp/iosApp.xcodeproj` > **Signing & Capabilities** > takımını seç.
3. Her yüklemede **Build** numarası (`CURRENT_PROJECT_VERSION`) bir artar. **Product > Archive > Distribute App >
   App Store Connect**.
4. TestFlight'ta kendini iç test grubuna ekle, uygulamayı iPhone'a kur ve şunları dene:
   - [ ] Apple ile giriş, çıkış, yeniden giriş; Apple hesabını silme (Ayarlar > Apple Hesabı > Apple ile Giriş Yap
         listesinden Clink gitmeli).
   - [ ] Yedek bir Google hesabını silme.
   - [ ] Aynı Google hesabı iki platformda aynı profili ve Clink+'ı gösteriyor.
   - [ ] Davet linkine dokununca uygulama açılıyor.
   - [ ] Bir iPhone ve bir Android aynı odada; ikisi de birer kez kurucu. Kartlar ve sohbet aynı.
   - [ ] Kurucu iPhone arka plana atılıp dönünce oda toparlanıyor.
   - [ ] Cup Pong atışı ve akıcılığı, titreşim, sohbette klavye, internetsiz açılış.
   - [ ] Aylık, ömür boyu, tema paketi ve geri yükleme (test ortamı gerçek para almaz).

## 9. Önce Android güncellemesi

iPhone'lar "çevrimiçi" bilgisini veritabanına `true` yerine `1` olarak yazar. Android'in **versionCode 10 ve öncesi** bunu
anlamaz: iPhone'daki oyuncuları çevrimdışı sanıp sıralarını atlar. Bu yüzden iPhone sürümü yayına girmeden önce:

1. Düzeltmeyi içeren yeni Android sürümünü (versionCode 11 ya da üstü) Play'de herkese aç.
2. Sonra Firestore'da `meta/app.minVersionCode` değerini o sürüme yükselt; eski Android'ler güncellemeye zorlanır.

## 10. Zorunlu güncelleme (iPhone)

Firestore'da `meta/app` belgesine `minIosBuild` (sayı) alanı ekle. Uygulamanın **Build** numarası bundan küçükse
güncelleme ekranı çıkar. Alan yoksa kimse kilitlenmez. Android'in alanı `minVersionCode` ayrıdır; biri öbürünü
etkilemez. Yükseltmeden önce yeni sürümün App Store'da herkese açılmış olduğundan emin ol.
