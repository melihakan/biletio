# iyzico Sandbox test kartları

Bu kartlar iyzico Sandbox ortamında ödeme senaryolarını denemek için kullanılır.

| Özellik | Yetersiz bakiye | Başarılı ödeme |
| --- | --- | --- |
| Kart numarası | `4111111111111129` | `5528790000000008` |
| Kart üzerindeki isim | `Test Kullanıcı` | `Test Kullanıcı` |
| Son kullanma tarihi | `12/2030` | `12/2030` |
| CVV | `123` | `123` |
| Kartın davranışı | Yetersiz bakiye (Not sufficient funds) hatası üretir. | Başarılı ödeme senaryosunu simüle eder. Halkbank MasterCard kredi kartıdır. |
| Biletio'da beklenen sonuç | Kesin ödeme reddi işlendiğinde bilet `FAILED / PAYMENT_FAILED` olur ve ayrılan kontenjan geri verilir. | Ödeme sonucu doğrulandığında ve rezervasyon süresi geçmediyse bilet `CONFIRMED` olur. |

Kaynak [iyzico test kartları](https://docs.iyzico.com/ek-bilgiler/test-kartlari).
