# Biletio

Kampüs etkinliklerini yönetmek, kontenjan ayırmak ve çevrim içi bilet satın almak için geliştirilmiş mikroservis tabanlı bir uygulama.

Biletio; React yönetim ve öğrenci arayüzünü, Spring Boot servislerini, Kafka üzerinden yürütülen satın alma akışını, iyzico Sandbox ödemelerini ve AWS Lambda ile bilet onay e-postalarını bir araya getirir.

[Kurulum](#kurulum) · [Yapılandırma](#yapılandırma) · [API belgeleri](#api-belgeleri) · [Testler](#testler) · [Sorun giderme](#sorun-giderme)

## Özellikler

- JWT ile kimlik doğrulama, oturum kapatma ve `ADMIN` / `STUDENT` yetkilendirmesi.
- Etkinlik oluşturma, güncelleme, silme ve satışları görüntüleme.
- Bilet talebinde kontenjan ayırma ve ödeme için **5 dakikalık rezervasyon**.
- iyzico Sandbox ödeme formu, ödeme sonucu doğrulama ve geç ödeme iptali.
- Ödeme reddinde veya rezervasyon süresi dolduğunda kontenjanı geri bırakma.
- `Idempotency-Key` ile aynı satın alma isteğinin tekrarlanmasını güvenli biçimde işleme.
- Kafka, Transactional Outbox ve Ticket servisinin yönettiği Saga ile servisler arası koordinasyon.
- Onaylanan biletler için AWS Lambda ve SMTP üzerinden e-posta bildirimi.
- Loki ve Grafana ile korelasyon kimliği üzerinden merkezi log takibi.
- Swagger UI, Postman koleksiyonu ve backend entegrasyon senaryoları.

## Teknolojiler

| Katman | Teknolojiler |
| --- | --- |
| Backend | Java 25, Spring Boot 4.1, Spring Security, Maven Wrapper |
| Frontend | React 19, TypeScript, Vite, Ant Design |
| Veritabanı | PostgreSQL 17, Liquibase |
| Mesajlaşma | Apache Kafka |
| Ödeme | iyzico Sandbox |
| E-posta | AWS Lambda, Spring Mail, SMTP |
| Loglama | Logback, Loki, Grafana |
| Çalıştırma ve CI | Docker Compose, Nginx, GitHub Actions |

## Mimari

Tarayıcıdaki Console, API isteklerini Gateway üzerinden gönderir. Her iş servisi kendi PostgreSQL veritabanını kullanır. Ticket servisi satın alma Saga'sını yönetir; Event kontenjanı, Payment ise ödeme işlemlerini yürütür. Servisler arası satın alma komutları ve sonuçları Kafka üzerinden taşınır.

```mermaid
flowchart LR
    Browser[Tarayıcı] --> Console[Console / Nginx]
    Console --> Gateway[API Gateway]
    Gateway --> Identity[Identity]
    Gateway --> Event[Event]
    Gateway --> Ticket[Ticket / Saga koordinatörü]
    Gateway --> Payment[Payment]
    Identity --> IdentityDB[(Identity DB)]
    Event --> EventDB[(Event DB)]
    Ticket --> TicketDB[(Ticket DB)]
    Payment --> PaymentDB[(Payment DB)]
    Ticket <--> Kafka[Kafka]
    Event <--> Kafka
    Payment <--> Kafka
    Payment --> Iyzico[iyzico Sandbox]
    Kafka --> Notification[Ticket bildirim tüketicisi]
    Notification --> Lambda[AWS Lambda]
    Lambda --> SMTP[SMTP]
```

Java servislerinin logları Loki'ye gönderilir ve Grafana'dan görüntülenir. AWS Lambda logları CloudWatch üzerinden izlenir.

| Modül | Sorumluluk | Yerel port |
| --- | --- | --- |
| `api-gateway` | API yönlendirme ve erişim kontrolü | 8080 |
| `identity-service` | Kullanıcılar, roller ve JWT | 8081 |
| `event-service` | Etkinlikler ve kontenjan | 8082 |
| `ticket-service` | Biletler, rezervasyon ve Saga koordinasyonu | 8083 |
| `payment-service` | Ödeme oturumları ve sağlayıcı entegrasyonu | 8084 |
| `console` | Öğrenci ve yönetici web arayüzü | 5173 |
| `ticket-mail-function` | Bilet onay e-postası gönderen Lambda fonksiyonu | AWS / yerelde 9000 |
| `biletio-observability` | Ortak loglama ve korelasyon altyapısı | — |
| `backend-tests` | Servislerin birlikte çalışmasını doğrulayan testler | Ayrı test portları |

## Kurulum

### Gereksinimler

Docker ile çalıştırmak için **Git, çalışan Docker Desktop veya Docker Engine ve Docker Compose v2** gerekir. Java, Maven ve Node.js Docker imajlarında bulunduğu için bu yöntemde bilgisayara ayrıca kurulmaları gerekmez.

İlk derlemede bağımlılıkları ve imajları indirmek için internet bağlantısı gerekir. Yerelde aynı portları kullanan Java servislerini ve frontend geliştirme sunucusunu önce durdurun.

### 1. Projeyi indirin

```sh
git clone https://github.com/melihakan/biletio.git
cd biletio
```

### 2. Entegrasyon ayarlarını hazırlayın

[Yapılandırma](#yapılandırma) bölümünden çalışma biçiminizi seçin:

- **iyzico ve AWS ile deneme:** Kendi Sandbox, AWS ve SMTP bilgilerinizi tanımlayın.
- **Dış servis hesabı olmadan deneme:** Payment sağlayıcısını `SIMULATION`, Ticket bildirimini `enabled: false` yapın. Bu modda gerçek ödeme formu ve e-posta akışı kullanılmaz.

### 3. Sistemi başlatın

Proje kökünde çalıştırın:

```sh
docker compose up -d --build --wait
```

Compose; dört veritabanını, Kafka'yı, Loki/Grafana'yı, beş Java servisini ve Console'u başlatır. Sağlık kontrolleri servislerin bağımlılıklarını bekler. `jwt-init`, JWT anahtar çiftini `.biletio/keys` altında oluşturur; mevcut anahtarları korur. Liquibase, veritabanı tablolarını ve başlangıç yöneticisini hazırlar.

İlk derleme ve servislerin hazır olması zaman alabilir. Durumu görmek için:

```sh
docker compose ps -a
```

`jwt-init` bir defalık çalışır; başarıyla tamamlandıktan sonra `Exited (0)` görünmesi normaldir. AWS Lambda ayrı dağıtılır; varsayılan Compose komutu AWS'deki fonksiyonu oluşturmaz veya güncellemez.

### 4. Uygulamayı açın

| Ekran | Adres | İlk kurulum girişi |
| --- | --- | --- |
| Biletio | [localhost:5173](http://localhost:5173) | `admin@subu.com` / `admin` |
| Swagger UI | [localhost:8080/swagger-ui/index.html](http://localhost:8080/swagger-ui/index.html) | API denemeleri için JWT |
| Grafana | [localhost:3000/d/biletio-logs](http://localhost:3000/d/biletio-logs) | `admin` / `biletio_dev` |
| Gateway sağlık kontrolü | [localhost:8080/actuator/health](http://localhost:8080/actuator/health) | — |

Başlangıç kullanıcısının rolü `ADMIN`, parolası BCrypt ile saklanır. Aynı e-posta adresli kullanıcı zaten varsa migration mevcut rolü veya parolayı değiştirmez. Bu giriş bilgileri yerel gösterim içindir. Arayüzden yeni kayıt olan kullanıcılar `STUDENT` rolüyle oluşturulur.

### 5. İlk bilet akışını deneyin

1. Yöneticiyle giriş yapıp gelecekte başlayacak bir etkinlik oluşturun.
2. Çıkış yapın, ayrı bir öğrenci hesabı oluşturun ve giriş yapın.
3. Etkinlikten bilet talep edin. Ücretli etkinlikte kontenjan ayrılır ve ödeme için beş dakikalık süre başlar.
4. iyzico modunda ödeme formunu açıp [Sandbox test kartlarıyla](payment-service/docs/cards.md) ödeme yapın. Başarıyla tamamlanan bilet `CONFIRMED` olur.
5. Başka bir rezervasyonda ödeme yapmadan süreyi doldurun; kontenjanın tekrar kullanılabildiğini kontrol edin.

Ücretsiz etkinliklerde ödeme formu açılmaz. E-posta akışını denemek için bildirim ayarlarını açın ve ulaşabildiğiniz bir e-posta adresiyle öğrenci hesabı oluşturun.

## Yapılandırma

Her servisin ayarları kendi `src/main/resources/application.yaml` dosyasında bulunur. Compose bu dosyaları konteynerlere salt okunur bağlar ve Docker ağına uygun veritabanı, Kafka ve servis adreslerini tanımlar.

Aşağıdaki örneklerde **mevcut YAML alanlarını düzenleyin**; aynı dosyada ikinci bir `biletio` bloğu oluşturmayın. Kendi hesap bilgilerinizi kullanın; gerçek anahtarları Git'e göndermeyin.

### Ödeme

`payment-service/src/main/resources/application.yaml` içindeki ilgili alanlar:

```yaml
biletio:
  payment:
    provider: IYZICO
    iyzico:
      api-key: "SANDBOX_API_KEY"
      secret-key: "SANDBOX_SECRET_KEY"
      callback-url: "http://localhost:8080/api/v1/payments/callback"
```

Callback adresi, ödeme formunu açan tarayıcıdan erişilebilir olmalıdır. Başka cihazdan denemede `localhost` yerine erişilebilir Gateway adresini kullanın.

Dış sağlayıcı olmadan temel akışı denemek için aynı dosyada:

```yaml
biletio:
  payment:
    provider: SIMULATION
    simulation-outcome: SUCCEEDED
```

Bu örnek, gerçek iyzico ödeme adımlarının doğrulaması yerine geçmez. Ayrıntılar: [ödeme ve süre aşımı](docs/PAYMENT.md).

### E-posta

AWS kullanımı için önce Lambda fonksiyonunu dağıtın ve SMTP ayarlarını hazırlayın: [SMTP / Lambda kurulumu](docs/EMAIL.md), [AWS çağırma yetkisi](docs/AWS_MAIL.md).

`ticket-service/src/main/resources/application.yaml` içindeki ilgili alanlar:

```yaml
biletio:
  notification:
    enabled: true
    lambda-mode: AWS
    function-name: biletio-ticket-mail
    aws-region: eu-north-1
    aws-access-key-id: "AWS_ACCESS_KEY_ID"
    aws-secret-access-key: "AWS_SECRET_ACCESS_KEY"
```

Identity, Event ve Ticket servislerindeki `biletio.notification.service-token` değerleri aynı ve boş olmayan bir değer olmalıdır. Lambda'nın SMTP bilgileri AWS ortamında tanımlanır. Ticket'in AWS anahtarları kendi YAML dosyasından okunur.

E-posta kullanmayacaksanız Ticket YAML'inde `biletio.notification.enabled: false` yapın. Yerel Lambda emülatörü kullanımı için `lambda-mode: LOCAL` ve SMTP ayarlarını hazırlayıp şu profili başlatın:

```sh
docker compose --profile notifications up -d --build --wait
```

### Ayar veya kod değişikliğini uygulama

Yalnızca YAML ayarı değiştiyse ilgili servisi yeniden başlatın:

```sh
docker compose restart payment-service ticket-service
```

Java veya Console kaynak kodu değiştiyse imajları yeniden derleyin:

```sh
docker compose up -d --build --wait
```

## Durdurma ve veriler

Sistemi durdurup konteynerleri kaldırmak için:

```sh
docker compose down
```

Bu komut kalıcı volume'leri korur. Veritabanları, Kafka mesajları ve log verileri sonraki başlangıçta kullanılmaya devam eder. `docker compose down -v` volume'leri de siler; yalnızca tüm yerel verileri sıfırlamak istediğinizde kullanın. JWT dosyaları ayrıca `.biletio/keys` dizinindedir.

## API belgeleri

Gateway çalışırken [Swagger UI](http://localhost:8080/swagger-ui/index.html) ekranından servis sözleşmesini seçebilirsiniz. Kaynak [OpenAPI YAML dosyaları](docs/openapi/) paketleme sırasında Gateway'e eklenir.

Yetkili istekler için:

1. Identity sözleşmesinden `POST /api/v1/auth/login` isteğini çalıştırın.
2. Yanıttaki `accessToken` değerini kopyalayın.
3. İlgili sözleşmenin **Authorize** alanına tokenı girin.

Yerel yönetici için örnek giriş isteği:

```sh
curl -X POST http://localhost:8080/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"admin@subu.com","password":"admin"}'
```

Gateway'in `/v3/api-docs` yanıtı iş servislerinin uç noktalarını birleştirmez. API'leri Swagger UI'daki sözleşme listesinden inceleyin.

Postman ile denemek için [koleksiyonu](docs/postman/Biletio.postman_collection.json) ve [yerel environment dosyasını](docs/postman/Biletio.local.postman_environment.json) içe aktarın. `adminPassword` değerini kendi hesabınıza göre doldurun. Gerçek ödeme, e-posta ve kesinti senaryoları için [test rehberini](docs/TEST_REHBERI.md) izleyin.

## Loglar ve Kafka mesajları

Servis loglarını terminalden takip edin:

```sh
docker compose logs -f --tail 100 ticket-service event-service payment-service
```

Grafana'da **Biletio Merkezi Loglar** panelini açın. Servis filtresini `All` yapın, kimlik filtrelerini boş bırakın ve zaman aralığını işlem zamanını kapsayacak şekilde seçin. Bir satın almayı izlemek için korelasyon veya bilet kimliğiyle filtreleyin. Ayrıntılar: [merkezi loglama](docs/LOGGING.md).

Kafka'ya ulaşan bilet onaylarını doğrudan okumak için:

```sh
docker compose exec kafka /opt/kafka/bin/kafka-console-consumer.sh \
  --bootstrap-server kafka:29092 \
  --topic biletio.ticket.confirmed.v1 \
  --from-beginning \
  --property print.key=true \
  --property print.timestamp=true
```

Komut saklanan mesajları gösterir ve yenilerini bekler; `Ctrl+C` ile çıkılır. Kontenjan komutları için topic'i `biletio.capacity.commands.v1` yapın. Compose içinde Kafka UI bulunmaz.

## Yerel geliştirme

Docker dışında Java servislerini çalıştırmak için **JDK 25**; Console için **Node.js 22.12 veya üzeri bir 22.x sürümü** ve npm kullanın. Sistem Maven kurulumu zorunlu değildir; projedeki Maven Wrapper kullanılır.

Compose uygulamaları açıksa önce bunları durdurun:

```sh
docker compose stop console api-gateway ticket-service payment-service event-service identity-service
```

Altyapıyı ve JWT anahtarlarını hazırlayın:

```sh
docker compose up -d --wait identity-db event-db ticket-db payment-db kafka loki grafana
docker compose run --rm --build jwt-init
./mvnw -pl biletio-observability -am install
```

Ardından aşağıdaki servisleri **ayrı terminallerde**, proje kökünden çalıştırın. Aynı uygulama sınıflarını IntelliJ'den de başlatabilirsiniz; çalışma dizini proje kökü olmalıdır.

```sh
./mvnw -pl identity-service spring-boot:run
./mvnw -pl event-service spring-boot:run
./mvnw -pl payment-service spring-boot:run
./mvnw -pl ticket-service spring-boot:run
./mvnw -pl api-gateway spring-boot:run
```

Console'u ayrı terminalde başlatın:

```sh
cd console
npm ci
npm run dev
```

Vite, `/api` isteklerini yerel Gateway'e yönlendirir. Docker ile çalışan Console ise üretim derlemesini Nginx üzerinden sunar.

## Testler

JDK 25 ve çalışan Docker ile proje kökünden backend entegrasyon testlerini çalıştırın:

```sh
./mvnw -Pbackend-tests verify
```

Test düzeneği ayrı portlar ve veritabanları kullanarak servisleri başlatır. Gerçek PostgreSQL ve Kafka ile satın alma, idempotency, ödeme sonucu, süre aşımı ve telafi akışları kontrol edilir. Ödeme için simülasyon ve yerel sağlayıcı düzeneği kullanılır; gerçek AWS, SMTP veya iyzico hesabı gerekmez. Ayrıntılar ve rapor konumları: [backend testleri](docs/BACKEND_TESTS.md).

Console tip kontrolü ve üretim derlemesi:

```sh
cd console
npm ci
npm run build
```

## GitHub Actions

[Biletio CI](.github/workflows/backend-tests.yaml), her push ve pull request için iki job çalıştırır:

| Job | Kontrol |
| --- | --- |
| Backend integration tests | Compose yapılandırması ve backend testleri |
| Console typecheck and build | TypeScript kontrolü ve Vite derlemesi |

Sonuçları deponun [Actions](https://github.com/melihakan/biletio/actions) ekranından izleyebilirsiniz. Test raporları, servis logları ve başarılı Console derlemesi artifact olarak 14 gün saklanır. Bu workflow uygulamayı veya Lambda fonksiyonunu dağıtmaz.

## Sorun giderme

| Belirti | Kontrol / çözüm |
| --- | --- |
| Port kullanımda hatası | Aynı porttaki IntelliJ servislerini veya frontend sunucusunu durdurun. |
| Bir servis hazır olmuyor | `docker compose ps -a` ve `docker compose logs --tail 100 SERVIS_ADI` ile durumu inceleyin. |
| İlk yönetici `admin` ile giriş yapamıyor | Aynı e-posta daha önce oluşturulduysa migration parolayı değiştirmez; mevcut hesabın parolasını kullanın. |
| `mvn: command not found` | Proje kökünde `./mvnw` kullanın; JDK 25 kurulu olmalıdır. |
| Ödeme formu açılamıyor | Payment sağlayıcısını, Sandbox anahtarlarını ve Payment loglarını kontrol edin. |
| Bilet alındı ama ödeme formu çıkmadı | Etkinliğin ücretsiz olup olmadığını ve Payment'in `SIMULATION` modunda olup olmadığını kontrol edin. |
| Bilet onaylandı ama e-posta gelmedi | Bildirim ayarlarını, ortak servis tokenını, Lambda çağırma yetkisini ve CloudWatch loglarını kontrol edin. |
| Loki bağlantı hatası | `docker compose ps loki` ve `docker compose logs --tail 100 loki` ile Loki'yi kontrol edin. |
| Grafana'da log görünmüyor | Zaman aralığını genişletin, servis filtresini `All` yapın ve kimlik filtrelerini temizleyin. |
