# Clink+ kurulumu (Google Play + App Store + RevenueCat + Firebase)

Bu rehber, uygulamadaki satın almaların gerçekten çalışması için konsollarda bir kez yapılacak işleri anlatır. Sıra
önemli; bir adım bir öncekinin sonucunu kullanır.

Ürün ve hak (entitlement) kimlikleri koddaki adlarla **birebir** aynı olmalı. Bir harf farkı olursa uygulama ürünü
bulamaz ya da satın alınan şey açılmaz.

| Ürün kimliği | Türü | Açtığı hak |
|---|---|---|
| `clink_plus_monthly` | Abonelik (1 ay, otomatik yenilenen) | `plus` |
| `clink_plus_lifetime` | Tek seferlik ürün | `plus` |
| `clink_plus_lifetime_winback` | Tek seferlik ürün (geri dönenlere indirimli) | `plus` |
| `pack_night2am` | Tek seferlik ürün | `pack_night2am` |
| `pack_night2am_winback` | Tek seferlik ürün | `pack_night2am` |
| `pack_office` | Tek seferlik ürün | `pack_office` |
| `pack_office_winback` | Tek seferlik ürün | `pack_office` |
| `pack_couples` | Tek seferlik ürün | `pack_couples` |
| `pack_couples_winback` | Tek seferlik ürün | `pack_couples` |
| `pack_classmates` | Tek seferlik ürün | `pack_classmates` |
| `pack_classmates_winback` | Tek seferlik ürün | `pack_classmates` |
| `pack_newfaces` | Tek seferlik ürün | `pack_newfaces` |
| `pack_newfaces_winback` | Tek seferlik ürün | `pack_newfaces` |
| `pack_phones` | Tek seferlik ürün | `pack_phones` |
| `pack_phones_winback` | Tek seferlik ürün | `pack_phones` |

## 0. Satın alma kodunu içeren sürümü Play'e yükle

Play Console, ürün oluşturmana ancak içinde ödeme kütüphanesi olan bir sürüm yüklendikten sonra izin verir.

1. RevenueCat anahtarı henüz yoksa sorun değil; bu sürüm anahtarsız da yüklenebilir. Anahtarı 3. adımda alınca yeni
   bir sürüm derleriz.
2. `versionCode` bir artırılmış AAB'yi (Claude derler) **Kapalı test > Alpha**'ya yükle ve incelemeye gönder.

## 1. Play Console: ürünler

**Tek seferlik ürünler:** Play Console > **Google Play ile para kazanın > Ürünler > Uygulama içi ürünler** >
**Ürün oluştur**. Tablodaki her tek seferlik ürün için:

- **Ürün kimliği:** tablodaki kimlik (sonradan değiştirilemez).
- **Ad / açıklama:** kullanıcının Play ödeme ekranında göreceği metin. Örnek: "Clink+ Lifetime", "Office theme pack".
- **Fiyat:** bir fiyat girip **Fiyatları güncelle** de; Play diğer ülkelerin fiyatlarını kendisi hesaplar.
- Kaydet ve **Etkinleştir**.

**Abonelik:** **Ürünler > Abonelikler > Abonelik oluştur**.

- **Ürün kimliği:** `clink_plus_monthly`, ad: "Clink+ Monthly".
- İçinde bir **temel plan** ekle: kimlik `monthly`, **otomatik yenilenen**, faturalandırma dönemi **1 ay**, fiyat gir.
- Temel planı **Etkinleştir**.

**Fiyat önerisi (ABD):** aylık 3,99 $, ömür boyu 9,99 $ (aylığın yaklaşık 3 katı), ömür boyu geri dönüş 6,99 $, tema
paketi 2,99 $, tema paketi geri dönüş 1,99 $. Karar senin; uygulama fiyatları her zaman mağazadan okur.

**Lisans test kullanıcıları:** Play Console ana sayfası > **Ayarlar > Lisans testi**. Test kullanıcılarının Gmail
adreslerini ekle, **Lisans yanıtı:** `RESPOND_NORMALLY`. Bu kişiler satın alırken gerçek para ödemez; abonelik
testte birkaç dakikada bir yenilenir.

## 2. Google Cloud: servis hesabı (RevenueCat'in Play'i okuyabilmesi için)

RevenueCat satın almaları doğrulamak için Play'e bir servis hesabıyla bağlanır. RevenueCat'in kendi rehberi her ekranı
resimli gösterir: RevenueCat panelinde Android uygulamasını eklerken çıkan **"Service Account credentials JSON"**
alanının yanındaki bağlantıdan aç. Kısaca:

1. Google Cloud Console'da Clink'in projesinde (Firebase projesiyle aynı: `clink-3b585`) **Google Play Android
   Developer API** ve **Google Play Developer Reporting API**'yi etkinleştir.
2. **IAM ve Yönetim > Hizmet hesapları > Hizmet hesabı oluştur**: ad `revenuecat`. **Pub/Sub Editor** ve
   **Monitoring Viewer** rollerini ver.
3. Hesabın **Anahtarlar** sekmesinden **JSON anahtarı** oluştur ve indir. Dosyayı `secrets/revenuecat-play.json`
   olarak kaydet. **Bu dosya asla git'e girmez** (`secrets/` zaten git dışında).
4. Play Console > **Kullanıcılar ve izinler > Yeni kullanıcıları davet et**: servis hesabının e-postasını yaz,
   uygulama olarak Clink'i seç ve **Finansal verileri görüntüleme**, **Siparişleri ve abonelikleri yönetme**
   izinlerini ver.

Google bu izni bazen 24-36 saatte etkinleştiriyor; RevenueCat'te "credentials valid" görünene kadar bekle.

## 3. RevenueCat

1. https://app.revenuecat.com adresinde hesap aç, **Clink** adında bir proje oluştur.
2. **Apps > + New > Google Play Store**: paket adı `com.mehmetbozkurt.clink`, 2. adımdaki JSON dosyasını yükle.
3. **Product catalog > Products**: tablodaki 13 ürünü Play'den içe aktar (**Import**).
4. **Product catalog > Entitlements**: yedi hak oluştur: `plus`, `pack_night2am`, `pack_office`, `pack_couples`, `pack_classmates`, `pack_newfaces`, `pack_phones`.
   Her hakka tablodaki ürünlerini bağla (**Attach**).
5. **Product catalog > Offerings**: `default` adında bir offering oluştur (uygulama bunu okumuyor ama RevenueCat
   istiyor).
6. **Project settings > API keys**: Android için olan **genel** anahtarı (`goog_` ile başlar) kopyala ve proje
   kökündeki `local.properties` dosyasına ekle:

   ```
   revenuecat.apiKey=goog_...
   ```

   `local.properties` git dışında. Anahtar yoksa uygulama sahte mağazayı kullanır ve hiçbir şey gerçekten satın
   alınamaz.

## 4. Firebase: RevenueCat eklentisi

Ücretli kartları Firestore kuralları korur: kurallar, kullanıcının giriş belgesinde (ID token) RevenueCat'in
yazdığı hakların listesine bakar. Bunu yazan şey Firebase'in RevenueCat eklentisidir.

1. Eklentiler Firebase'in **Blaze** (kullandıkça öde) planını ister. Firebase Console > **Kullanım ve
   faturalandırma**'dan Blaze'e geç. Bu boyutta bir uygulamada ücretsiz kota genelde yeterli olur; istersen bir
   bütçe uyarısı (ör. 5 $) ekle.
2. Firebase Console > **Extensions > Keşfet** > **"Enable In-App Purchases with RevenueCat"** eklentisini kur.
3. Kurulum ayarlarında:
   - **Set custom claims:** **ENABLED** (en önemli ayar bu).
   - Konum: Firestore'un konumuna en yakın bölge.
   - Diğer koleksiyon ayarları boş kalabilir.
   - **RevenueCat webhook event secret:** uzun, rastgele bir metin uydur ve bir kenara not et.
4. Kurulum bitince eklentinin sayfasında bir **webhook URL'si** görünür. RevenueCat > **Integrations > Firebase**
   bölümüne bu URL'yi ve 3. adımdaki gizli metni gir.
5. Eklentinin yazdığı hak listesinin adını kontrol et: `revenueCatEntitlements` olmalı. Başka bir ad yazıyorsa Claude'a
   söyle; `firebase/firestore.rules` ve `FirebaseAuthService.refreshClaims` bu adı kullanıyor.

## 5. Firestore kurallarını yayınla

```
firebase deploy --only firestore:rules
```

## 6. Ücretli kartları sunucuya yükle

`content/paid.json` içindeki kartlar Firestore'a gider; uygulamaya hiçbir zaman gömülmez.

```
.\gradlew.bat :tools:content-import:run
```

Araç `secrets/firebase-admin.json` anahtarını kullanır.

## 7. Uygulamayı anahtarla derleyip test et

1. `local.properties` içinde `revenuecat.apiKey` varken Claude yeni bir AAB derler (`versionCode` bir artar), sen
   Kapalı test'e yüklersin.
2. Bir lisans test kullanıcısının telefonunda Play'den güncelle ve dene:
   - Aylık al → Spicy kartlarının hepsi ve 2 seçim hakkı açılır.
   - Bir tema seç → paket açılır.
   - Test aboneliğinin süresinin dolmasını bekle (birkaç dakika) → kilitlenir, geri dönüş fiyatları görünür.
   - Seçtiğin bir paketi geri dönüş fiyatından al → seçim hakkı geri gelir.
   - Ömür boyu al, tek tema paketi al.
   - İkinci bir telefonda aynı hesapla **Satın almaları geri yükle**.
   - Online: temalı oda kur, temayı almamış misafir katılsın → misafir kartları görür.

## 8. Google'ın inceleme hesabına Clink+ ver

Play'e verdiğin inceleme hesabının ücretli içeriği görebilmesi gerekiyor.

1. O Gmail hesabıyla uygulamada bir kez Google ile giriş yap.
2. Firebase Console > **Authentication > Users**'ta o hesabın **Kullanıcı UID**'sini kopyala.
3. RevenueCat > **Customers**'ta bu UID'yi ara, müşteri sayfasında **Grant entitlement** ile `plus` hakkını
   **Lifetime** olarak ver.
4. Play Console > **Uygulama içeriği > Oturum açma bilgileri**'nde "Diğer bilgiler" metnini şöyle güncelle:
   "This account already has Clink+ (all paid content)."

## 9. App Store (iPhone)

Apple Developer üyeliğinden ve [app-store.md](app-store.md)'nin 3. bölümünden (uygulama kaydı, sözleşme, vergi, banka)
sonra yapılır. Firestore kuralları, Firebase eklentisi ve ücretli kartlar iki platformda ortaktır; onlara dokunulmaz.

### Ürünler

Ürün kimlikleri en üstteki tabloyla **birebir** aynı. App Store'da bir kimlik silinse bile tekrar kullanılamaz.

1. App Store Connect > Clink > **Monetization > Subscriptions**: `Clink+` adında bir grup, içinde
   `clink_plus_monthly`, süre **1 month**.
2. **Monetization > In-App Purchases**: tablodaki `clink_plus_lifetime` ve bütün `pack_...` ürünleri, türü
   **Non-Consumable**. `clink_plus_lifetime_winback`'i açma, uygulama onu satmıyor.
3. Her ürüne fiyat, 5 dilde ad/açıklama ve inceleme için bir ekran görüntüsü (mağaza ekranı) ekle. Durum **Ready to
   Submit** olmalı. İlk sürümde ürünleri sürüm sayfasındaki **In-App Purchases and Subscriptions** bölümünden sürümle
   birlikte gönder; yoksa incelemeye girmezler.

iPhone'da aylık planın geri dönüş indirimi yok: geri dönen kişi aylık planı normal fiyattan görür. Tema paketlerinin
geri dönüş ürünleri iki platformda da çalışır.

### RevenueCat

1. **Apps > + New > App Store**, bundle ID `com.mehmetbozkurt.clink`. RevenueCat'in istediği **In-App Purchase Key**
   (`.p8`), App Store Connect > **Users and Access > Integrations > In-App Purchase**'dan alınır. Dosya `secrets/`
   içinde durur, git'e girmez.
2. Ürünleri içe aktar ve Android'dekilerle **aynı** haklara bağla (`plus`, `pack_...`). Yeni hak açma: böylece bir
   platformda alınan, aynı hesapla girilen öbür platformda da açık olur.
3. **API keys**'ten iOS'un genel anahtarını (`appl_` ile başlar) al, `local.properties`'e ekle:

   ```
   revenuecat.iosApiKey=appl_...
   ```

   Anahtar yoksa uygulama sahte mağazayı kullanır. Arşiv (mağaza sürümü) derlemesi anahtar yoksa hata verip durur.

### Deneme

App Store Connect > **Users and Access > Sandbox** bölümünde bir test hesabı aç; TestFlight'ta da gerçek para alınmaz.
7. bölümdeki listeyi iPhone'da yap. Ek olarak: Android'de alınmış Clink+, aynı Google hesabıyla girilen iPhone'da açık
olmalı ve "Aboneliği yönet" aboneliğin alındığı mağazayı açmalı.
