package com.melih.biletio.payment.checkout;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
class IyzicoClient {

    private static final String INITIALIZE = "/payment/iyzipos/checkoutform/initialize/auth/ecom";
    private static final String RETRIEVE = "/payment/iyzipos/checkoutform/auth/ecom/detail";
    private final String baseUrl;
    private final String apiKey;
    private final String secretKey;
    private final String callbackUrl;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    IyzicoClient(
            @Value("${biletio.payment.iyzico.base-url}") String baseUrl,
            @Value("${biletio.payment.iyzico.api-key}") String apiKey,
            @Value("${biletio.payment.iyzico.secret-key}") String secretKey,
            @Value("${biletio.payment.iyzico.callback-url}") String callbackUrl,
            ObjectMapper objectMapper) {
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
        this.secretKey = secretKey;
        this.callbackUrl = callbackUrl;
        this.objectMapper = objectMapper;
    }

    Checkout initialize(long ticketId, String buyerId, String conversationId, long amountMinor, String currency) {
        BigDecimal amount = BigDecimal.valueOf(amountMinor, 2);
        Map<String, Object> buyer = Map.of(
                "id", buyerId, "name", "Sandbox", "surname", "User", "identityNumber", "11111111111",
                "email", "sandbox@example.com", "gsmNumber", "+905350000000",
                "registrationAddress", "Sandbox Campus", "city", "Istanbul", "country", "Turkey", "ip", "127.0.0.1");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("locale", "tr");
        body.put("conversationId", conversationId);
        body.put("price", amount);
        body.put("paidPrice", amount);
        body.put("currency", currency);
        body.put("basketId", Long.toString(ticketId));
        body.put("paymentGroup", "PRODUCT");
        body.put("callbackUrl", callbackUrl);
        body.put("enabledInstallments", List.of(1));
        body.put("buyer", buyer);
        body.put("billingAddress", Map.of("contactName", "Sandbox User", "city", "Istanbul",
                "country", "Turkey", "address", "Sandbox Campus"));
        body.put("basketItems", List.of(Map.of("id", Long.toString(ticketId), "name", "Event ticket",
                "category1", "Event", "itemType", "VIRTUAL", "price", amount)));
        JsonNode response = post(INITIALIZE, body);
        requireSuccess(response);
        requireEqual(response, "conversationId", conversationId);
        verifySignature(response, "conversationId", "token");
        String token = required(response, "token");
        URI page = URI.create(required(response, "paymentPageUrl"));
        if (!"https".equals(page.getScheme()) || !"sandbox-cpp.iyzipay.com".equals(page.getHost())) {
            throw new IllegalStateException("Unexpected Sandbox checkout URL.");
        }
        return new Checkout(token, page.toString(), response.path("tokenExpireTime").asLong(1800));
    }

    JsonNode retrieve(String token, String conversationId) {
        JsonNode response = post(RETRIEVE, Map.of("locale", "tr", "conversationId", conversationId, "token", token));
        if ("success".equals(response.path("status").asText())) {
            requireEqual(response, "conversationId", conversationId);
            requireEqual(response, "token", token);
            verifySignature(response, "paymentStatus", "paymentId", "currency", "basketId",
                    "conversationId", "paidPrice", "price", "token");
        }
        return response;
    }

    void validatePayment(JsonNode response, long ticketId, long amountMinor, String currency) {
        requireEqual(response, "basketId", Long.toString(ticketId));
        requireEqual(response, "currency", currency);
        BigDecimal amount = BigDecimal.valueOf(amountMinor, 2);
        if (amount.compareTo(new BigDecimal(required(response, "price"))) != 0
                || amount.compareTo(new BigDecimal(required(response, "paidPrice"))) != 0) {
            throw new IllegalStateException("Sandbox payment amount does not match the reservation.");
        }
        required(response, "paymentId");
    }

    void cancel(String paymentId, String conversationId) {
        JsonNode result = post("/payment/cancel", Map.of("locale", "tr", "conversationId", conversationId,
                "paymentId", paymentId, "ip", "127.0.0.1"));
        requireSuccess(result);
        requireEqual(result, "paymentId", paymentId);
    }

    private JsonNode post(String path, Map<String, Object> payload) {
        if (apiKey.isBlank() || secretKey.isBlank()) {
            throw new IllegalStateException("IYZICO_API_KEY and IYZICO_SECRET_KEY are required for Sandbox checkout.");
        }
        String body = objectMapper.writeValueAsString(payload);
        String randomKey = UUID.randomUUID().toString();
        String authorization = "apiKey:" + apiKey + "&randomKey:" + randomKey + "&signature:" + hmac(randomKey + path + body);
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .header("x-iyzi-rnd", randomKey)
                .header("Authorization", "IYZWSv2 " + Base64.getEncoder()
                        .encodeToString(authorization.getBytes(StandardCharsets.UTF_8)))
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8)).build();
        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IllegalStateException("Sandbox request failed with HTTP " + response.statusCode());
            }
            return objectMapper.readTree(response.body());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Sandbox request interrupted.");
        } catch (java.io.IOException ex) {
            throw new IllegalStateException("Sandbox connection failed.");
        }
    }

    private void verifySignature(JsonNode response, String... fields) {
        String[] values = new String[fields.length];
        for (int index = 0; index < fields.length; index++) {
            String field = fields[index];
            String value = response.path(field).asText("");
            if (("price".equals(field) || "paidPrice".equals(field)) && !value.isBlank()) {
                value = new BigDecimal(value).stripTrailingZeros().toPlainString();
            }
            values[index] = value;
        }
        String expected = hmac(String.join(":", values));
        String provided = required(response, "signature");
        if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), provided.getBytes(StandardCharsets.UTF_8))) {
            throw new IllegalStateException("Sandbox response signature is invalid.");
        }
    }

    private String hmac(String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secretKey.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Cannot sign Sandbox request.", ex);
        }
    }

    private void requireSuccess(JsonNode response) {
        if (!"success".equals(response.path("status").asText())) {
            throw new IllegalStateException("Sandbox rejected request. Error code=" + response.path("errorCode").asText("unknown"));
        }
    }

    private String required(JsonNode response, String field) {
        String value = response.path(field).asText("");
        if (value.isBlank()) {
            throw new IllegalStateException("Sandbox response is missing " + field);
        }
        return value;
    }

    private void requireEqual(JsonNode response, String field, String expected) {
        if (!expected.equals(required(response, field))) {
            throw new IllegalStateException("Sandbox response does not match " + field);
        }
    }

    record Checkout(String token, String url, long validitySeconds) {
    }
}
