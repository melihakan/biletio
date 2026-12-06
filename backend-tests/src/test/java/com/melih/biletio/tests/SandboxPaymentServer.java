package com.melih.biletio.tests;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

final class SandboxPaymentServer implements AutoCloseable {

    private final HttpServer server;
    private final ObjectMapper mapper = new ObjectMapper();
    private final Map<String, JsonNode> sessions = new ConcurrentHashMap<>();
    private final Map<Long, String> tokens = new ConcurrentHashMap<>();
    private final Map<String, String> outcomes = new ConcurrentHashMap<>();
    private final Set<String> cancelled = ConcurrentHashMap.newKeySet();
    private final Set<String> invalidSignatures = ConcurrentHashMap.newKeySet();

    SandboxPaymentServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 18100), 0);
        server.createContext("/", this::handle);
        server.start();
    }

    String token(long ticketId) {
        return tokens.get(ticketId);
    }

    void complete(long ticketId, String result) {
        outcomes.put(token(ticketId), result);
    }

    void invalidSignature(long ticketId, boolean invalid) {
        if (invalid) invalidSignatures.add(token(ticketId));
        else invalidSignatures.remove(token(ticketId));
    }

    boolean cancelled(long ticketId) {
        return cancelled.contains("payment-" + token(ticketId));
    }

    private void handle(HttpExchange exchange) throws IOException {
        try {
            String request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String path = exchange.getRequestURI().getPath();
            String random = exchange.getRequestHeaders().getFirst("x-iyzi-rnd");
            String auth = exchange.getRequestHeaders().getFirst("Authorization");
            String expected = "IYZWSv2 " + Base64.getEncoder().encodeToString(("apiKey:test-key&randomKey:" + random
                    + "&signature:" + hmac(random + path + request)).getBytes(StandardCharsets.UTF_8));
            if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), auth.getBytes(StandardCharsets.UTF_8))) {
                throw new IllegalArgumentException("Invalid provider request signature");
            }
            JsonNode body = mapper.readTree(request);
            Map<String, Object> response = new LinkedHashMap<>();
            response.put("status", "success");
            response.put("conversationId", body.path("conversationId").asText());
            if (path.endsWith("/initialize/auth/ecom")) {
                String token = UUID.randomUUID().toString();
                sessions.put(token, body);
                tokens.put(body.path("basketId").asLong(), token);
                response.put("token", token);
                response.put("tokenExpireTime", 1800);
                response.put("paymentPageUrl", "https://sandbox-cpp.iyzipay.com?token=" + token);
                response.put("signature", hmac(body.path("conversationId").asText() + ":" + token));
            } else if (path.endsWith("/auth/ecom/detail")) {
                String token = body.path("token").asText();
                JsonNode original = sessions.get(token);
                String outcome = outcomes.get(token);
                if (outcome == null) {
                    response.put("status", "failure");
                    response.put("errorCode", "100001");
                } else {
                    response.put("token", token);
                    response.put("paymentStatus", outcome);
                    response.put("paymentId", "payment-" + token);
                    response.put("basketId", original.path("basketId").asText());
                    response.put("currency", original.path("currency").asText());
                    String amount = new java.math.BigDecimal(original.path("price").asText()).stripTrailingZeros().toPlainString();
                    response.put("price", amount);
                    response.put("paidPrice", amount);
                    String signed = outcome + ":payment-" + token + ":" + response.get("currency") + ":"
                            + response.get("basketId") + ":" + response.get("conversationId") + ":" + amount + ":" + amount + ":" + token;
                    response.put("signature", invalidSignatures.contains(token) ? "invalid" : hmac(signed));
                }
            } else if (path.equals("/payment/cancel")) {
                String paymentId = body.path("paymentId").asText();
                cancelled.add(paymentId);
                response.put("paymentId", paymentId);
            } else {
                throw new IllegalArgumentException("Unexpected provider endpoint");
            }
            byte[] output = mapper.writeValueAsBytes(response);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, output.length);
            exchange.getResponseBody().write(output);
        } catch (Exception ex) {
            byte[] output = "{}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(400, output.length);
            exchange.getResponseBody().write(output);
        } finally {
            exchange.close();
        }
    }

    private String hmac(String message) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec("test-secret".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(message.getBytes(StandardCharsets.UTF_8)));
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
