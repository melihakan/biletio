package com.melih.biletio.tests;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import com.melih.biletio.tests.BackendStack.ApiResponse;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import tools.jackson.databind.JsonNode;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class BackendIT {

    private final BackendStack stack = new BackendStack();
    private SandboxPaymentServer sandbox;
    private String admin;
    private String student;
    private String otherStudent;

    @BeforeAll
    void startBackend() throws Exception {
        stack.start();
        String adminEmail = register();
        assertNotNull(stack.sql("identity", "UPDATE user_account SET role = 'ADMIN' WHERE email = ? RETURNING id", adminEmail));
        admin = login(adminEmail);
        student = login(register());
        otherStudent = login(register());
    }

    @AfterAll
    void stopBackend() throws Exception {
        if (sandbox != null) sandbox.close();
        stack.close();
    }

    @Test
    @Order(1)
    @DisplayName("Geçersiz login/kayıt ve bozuk JSON 400 döner; kullanıcı oluşmaz")
    void invalidAuthenticationInputDoesNotPersistAnAccount() throws Exception {
        String before = stack.sql("identity", "SELECT count(*) FROM user_account");
        ApiResponse invalidLogin = stack.post("/api/v1/auth/login", null, Map.of("email", "invalid", "password", ""), null);
        assertEquals(400, invalidLogin.code());
        assertEquals("INVALID_REQUEST", invalidLogin.body().path("status").asText());
        assertFalse(invalidLogin.body().hasNonNull("accessToken"));
        ApiResponse invalidRegistration = stack.post("/api/v1/auth/register", null,
                Map.of("email", "invalid", "password", "123"), null);
        assertEquals(400, invalidRegistration.code());
        assertEquals("INVALID_REQUEST", invalidRegistration.body().path("status").asText());
        assertEquals(400, stack.post(18080, "/api/v1/auth/login", null, "{", null).code());
        assertEquals(before, stack.sql("identity", "SELECT count(*) FROM user_account"));
    }

    @Test
    @Order(2)
    @DisplayName("Geçersiz etkinlik/bilet/sayfalama ve eksik veya bozuk Idempotency-Key 400 döner")
    void invalidBusinessInputDoesNotPersistData() throws Exception {
        String eventsBefore = stack.sql("event", "SELECT count(*) FROM campus_event");
        String ticketsBefore = stack.sql("ticket", "SELECT count(*) FROM ticket");
        ApiResponse event = stack.post("/api/v1/events/create", admin,
                Map.of("title", "", "location", "Hall", "startsAt", Instant.now().minusSeconds(60).toString(),
                        "capacity", 0, "amountMinor", -1, "currency", "try"), null);
        assertEquals(400, event.code());
        assertEquals("INVALID_REQUEST", event.body().path("status").asText());
        assertEquals(400, stack.post("/api/v1/tickets/create", student, Map.of("eventId", -1), UUID.randomUUID().toString()).code());
        assertEquals(400, stack.post("/api/v1/tickets/create", student, Map.of("eventId", 1), null).code());
        assertEquals(400, stack.post("/api/v1/tickets/create", student, Map.of("eventId", 1), "not-a-uuid").code());
        assertEquals(400, stack.post("/api/v1/tickets/search", student,
                Map.of("pagingContext", Map.of("page", -1, "size", 101)), null).code());
        assertEquals(eventsBefore, stack.sql("event", "SELECT count(*) FROM campus_event"));
        assertEquals(ticketsBefore, stack.sql("ticket", "SELECT count(*) FROM ticket"));
    }

    @Test
    @Order(3)
    @DisplayName("Tokensız/geçersiz token ile gateway ve doğrudan servis erişimi 401 döner")
    void anonymousAndInvalidBearerAreRejected() throws Exception {
        assertEquals(401, stack.post("/api/v1/events/search", null, Map.of(), null).code());
        assertEquals(401, stack.post("/api/v1/events/search", "invalid.token.value", Map.of(), null).code());
        assertEquals(401, stack.post(18083, "/api/v1/tickets/search", null, "{}", null).code());
        ApiResponse wrongPassword = stack.post("/api/v1/auth/login", null,
                Map.of("email", "missing@example.com", "password", "wrong-password"), null);
        assertEquals(401, wrongPassword.code());
        assertFalse(wrongPassword.body().hasNonNull("accessToken"));
    }

    @Test
    @Order(4)
    @DisplayName("STUDENT yönetim işlemlerinde gateway ve servis tarafından 403 ile reddedilir")
    void studentCannotUseAdministrationEndpoints() throws Exception {
        String before = stack.sql("event", "SELECT count(*) FROM campus_event");
        assertEquals(403, stack.post("/api/v1/events/create", student, eventRequest(1), null).code());
        assertEquals(403, stack.post(18082, "/api/v1/events/create", student,
                "{\"title\":\"Forbidden\"}", null).code());
        assertEquals(403, stack.post("/api/v1/users/search", student, Map.of(), null).code());
        assertEquals(403, stack.post("/api/v1/tickets/admin/search", student, Map.of(), null).code());
        assertEquals(before, stack.sql("event", "SELECT count(*) FROM campus_event"));
    }

    @Test
    @Order(5)
    @DisplayName("Başarılı satın alma Kafka üzerinden CONFIRMED olur ve tek ödeme alınır")
    void purchaseConfirmsWithOnePayment() throws Exception {
        long eventId = createEvent(2);
        long ticketId = createTicket(eventId, student, UUID.randomUUID().toString());
        JsonNode ticket = awaitTerminal(ticketId, student);
        assertEquals("CONFIRMED", ticket.path("state").asText());
        assertEquals(2500, ticket.path("amountMinor").asLong());
        assertEquals("TRY", ticket.path("currency").asText());
        assertEquals(1, available(eventId));
        assertEquals("1", stack.sql("payment", "SELECT count(*) FROM payment WHERE ticket_id = ? AND outcome = 'SUCCEEDED'", ticketId));
    }

    @Test
    @Order(6)
    @DisplayName("Başka kullanıcıya ait bilet gateway ve servis üzerinden okunamaz")
    void ticketOwnershipIsEnforced() throws Exception {
        long ticketId = createTicket(createEvent(1), student, UUID.randomUUID().toString());
        assertEquals("CONFIRMED", awaitTerminal(ticketId, student).path("state").asText());
        ApiResponse answer = stack.post("/api/v1/tickets/get", otherStudent, Map.of("ticketId", ticketId), null);
        assertEquals(404, answer.code());
        assertFalse(answer.body().hasNonNull("ticket"));
        assertEquals(404, stack.post(18083, "/api/v1/tickets/get", otherStudent,
                "{\"ticketId\":" + ticketId + "}", null).code());
    }

    @Test
    @Order(7)
    @DisplayName("Aynı idempotency anahtarıyla eşzamanlı talepler tek bilet ve tek ödeme oluşturur")
    void concurrentRetriesCreateExactlyOnePurchase() throws Exception {
        long eventId = createEvent(10);
        String key = UUID.randomUUID().toString();
        List<Callable<Long>> requests = new ArrayList<>();
        for (int index = 0; index < 8; index++) {
            requests.add(() -> createTicket(eventId, student, key));
        }
        List<Long> ticketIds = concurrently(requests);
        assertEquals(1, new HashSet<>(ticketIds).size());
        long ticketId = ticketIds.getFirst();
        assertEquals("CONFIRMED", awaitTerminal(ticketId, student).path("state").asText());
        assertEquals(9, available(eventId));
        assertEquals("1", stack.sql("ticket", "SELECT count(*) FROM ticket WHERE request_key = ?", UUID.fromString(key)));
        assertEquals("1", stack.sql("payment", "SELECT count(*) FROM payment WHERE ticket_id = ?", ticketId));
        assertEquals(409, stack.post("/api/v1/tickets/create", student,
                Map.of("eventId", createEvent(1)), key).code());
    }

    @Test
    @Order(8)
    @DisplayName("3 kontenjana 12 eşzamanlı talepte yalnızca 3 bilet onaylanır; kontenjan aşılmaz")
    void concurrentPurchasesNeverOversellCapacity() throws Exception {
        long eventId = createEvent(3);
        List<Callable<Long>> requests = new ArrayList<>();
        for (int index = 0; index < 12; index++) {
            requests.add(() -> createTicket(eventId, student, UUID.randomUUID().toString()));
        }
        List<Long> ticketIds = concurrently(requests);
        int confirmed = 0;
        int rejected = 0;
        for (long ticketId : ticketIds) {
            JsonNode ticket = awaitTerminal(ticketId, student);
            if ("CONFIRMED".equals(ticket.path("state").asText())) {
                confirmed++;
            } else {
                assertEquals("FAILED", ticket.path("state").asText());
                assertEquals("CAPACITY_REJECTED", ticket.path("failureReason").asText());
                rejected++;
            }
            assertTrue(available(eventId) >= 0);
        }
        assertEquals(3, confirmed);
        assertEquals(9, rejected);
        assertEquals(0, available(eventId));
        assertEquals("3", stack.sql("event", "SELECT count(*) FROM capacity_reservation WHERE event_id = ? AND NOT released", eventId));
        assertEquals("3", stack.sql("payment", "SELECT count(*) FROM payment WHERE event_id = ?", eventId));
    }

    @Test
    @Order(9)
    @DisplayName("Olmayan etkinlik kontenjan reddiyle sonlanır; ödeme oluşturulmaz")
    void missingEventDoesNotChargePayment() throws Exception {
        long ticketId = createTicket(Long.MAX_VALUE, student, UUID.randomUUID().toString());
        JsonNode ticket = awaitTerminal(ticketId, student);
        assertEquals("FAILED", ticket.path("state").asText());
        assertEquals("CAPACITY_REJECTED", ticket.path("failureReason").asText());
        assertEquals("0", stack.sql("payment", "SELECT count(*) FROM payment WHERE ticket_id = ?", ticketId));
    }

    @Test
    @Order(10)
    @DisplayName("Logout sonrası aynı JWT ile gateway erişimi 401 döner")
    void loggedOutTokenIsRejectedByGateway() throws Exception {
        String token = login(register());
        assertEquals(204, stack.post("/api/v1/auth/logout", token, Map.of(), null).code());
        assertEquals(401, stack.post("/api/v1/events/search", token, Map.of(), null).code());
    }

    @Test
    @Order(11)
    @DisplayName("Ödeme reddinde Saga kontenjanı geri verir; aynı kontenjan yeniden satılabilir")
    void declinedPaymentCompensatesAndCapacityCanBeSoldAgain() throws Exception {
        long eventId = createEvent(1);
        try {
            stack.restartPayment("DECLINED");
            long declinedTicket = createTicket(eventId, student, UUID.randomUUID().toString());
            JsonNode failed = awaitTerminal(declinedTicket, student);
            assertEquals("FAILED", failed.path("state").asText());
            assertEquals("PAYMENT_FAILED", failed.path("failureReason").asText());
            assertEquals(1, available(eventId));
            assertEquals("true", stack.sql("event", "SELECT released::text FROM capacity_reservation WHERE ticket_id = ?", declinedTicket));
            assertEquals("DECLINED", stack.sql("payment", "SELECT outcome FROM payment WHERE ticket_id = ?", declinedTicket));
            assertEquals("CAPACITY_RELEASED", stack.sql("event",
                    "SELECT result_type FROM capacity_command WHERE ticket_id = ? AND command_type = 'RELEASE_CAPACITY'", declinedTicket));
        } finally {
            stack.restartPayment("SUCCEEDED");
        }
        long nextTicket = createTicket(eventId, otherStudent, UUID.randomUUID().toString());
        assertEquals("CONFIRMED", awaitTerminal(nextTicket, otherStudent).path("state").asText());
        assertEquals(0, available(eventId));
    }

    @Test
    @Order(12)
    @DisplayName("Sandbox ödemesi kullanıcı tamamlayana kadar bekler; oturum sahipliği ve imza doğrulanır")
    void sandboxCheckoutWaitsForPaymentAndValidatesTheResult() throws Exception {
        sandbox = new SandboxPaymentServer();
        stack.restartSandboxPayment();
        long eventId = createEvent(1);
        long ticketId = createTicket(eventId, student, UUID.randomUUID().toString());
        JsonNode reserved = awaitState(ticketId, "PENDING_PAYMENT");
        long seconds = Duration.between(Instant.now(), Instant.parse(reserved.path("expiresAt").asText())).toSeconds();
        assertTrue(seconds > 280 && seconds <= 300);
        assertEquals(0, available(eventId));
        assertEquals(404, stack.post("/api/v1/payments/checkout", otherStudent, Map.of("ticketId", ticketId), null).code());
        assertEquals(401, stack.post("/api/v1/payments/checkout", null, Map.of("ticketId", ticketId), null).code());
        ApiResponse checkout = awaitCheckout(ticketId);
        assertEquals(checkout.body().path("checkoutUrl").asText(), awaitCheckout(ticketId).body().path("checkoutUrl").asText());
        assertEquals("PENDING_PAYMENT", awaitState(ticketId, "PENDING_PAYMENT").path("state").asText());
        sandbox.invalidSignature(ticketId, true);
        sandbox.complete(ticketId, "SUCCESS");
        assertEquals(503, callback(sandbox.token(ticketId)));
        assertEquals("PENDING_PAYMENT", awaitState(ticketId, "PENDING_PAYMENT").path("state").asText());
        sandbox.invalidSignature(ticketId, false);
        assertEquals(200, callback(sandbox.token(ticketId)));
        assertEquals(200, callback(sandbox.token(ticketId)));
        assertEquals("CONFIRMED", awaitTerminal(ticketId, student).path("state").asText());
        assertEquals("1", stack.sql("payment", "SELECT count(*) FROM payment WHERE ticket_id = ?", ticketId));
    }

    @Test
    @Order(13)
    @DisplayName("Ödeme yapılmayan rezervasyon sunucuda sona erer; son yer başka kullanıcıya açılır")
    void unpaidReservationExpiresAndLatePaymentIsCancelled() throws Exception {
        long eventId = createEvent(1);
        long ticketId = createTicket(eventId, student, UUID.randomUUID().toString());
        awaitState(ticketId, "PENDING_PAYMENT");
        awaitCheckout(ticketId);
        long rejected = createTicket(eventId, otherStudent, UUID.randomUUID().toString());
        assertEquals("CAPACITY_REJECTED", awaitTerminal(rejected, otherStudent).path("failureReason").asText());
        stack.sql("ticket", "UPDATE ticket SET expires_at = CURRENT_TIMESTAMP - INTERVAL '1 second' WHERE id = ? RETURNING id", ticketId);
        stack.sql("payment", "UPDATE payment_checkout SET expires_at = CURRENT_TIMESTAMP - INTERVAL '1 second' WHERE ticket_id = ? RETURNING ticket_id", ticketId);
        assertEquals("RESERVATION_EXPIRED", awaitTerminal(ticketId, student).path("failureReason").asText());
        assertEquals(1, available(eventId));
        assertEquals(409, stack.post("/api/v1/payments/checkout", student, Map.of("ticketId", ticketId), null).code());
        sandbox.complete(ticketId, "SUCCESS");
        assertEquals(200, callback(sandbox.token(ticketId)));
        assertTrue(sandbox.cancelled(ticketId));
        assertEquals("FAILED", awaitTerminal(ticketId, student).path("state").asText());
        long next = createTicket(eventId, otherStudent, UUID.randomUUID().toString());
        long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (!"PENDING_PAYMENT".equals(stack.sql("ticket", "SELECT state FROM ticket WHERE id = ?", next))) {
            assertTrue(System.nanoTime() < deadline);
            Thread.sleep(200);
        }
        assertEquals(0, available(eventId));
    }

    @Test
    @Order(14)
    @DisplayName("iyzico reddi Saga telafisini başlatır ve ödeme tekrarı ek kayıt oluşturmaz")
    void sandboxDeclineReleasesCapacity() throws Exception {
        long eventId = createEvent(1);
        long ticketId = createTicket(eventId, student, UUID.randomUUID().toString());
        awaitState(ticketId, "PENDING_PAYMENT");
        awaitCheckout(ticketId);
        sandbox.complete(ticketId, "FAILURE");
        assertEquals(200, callback(sandbox.token(ticketId)));
        assertEquals("PAYMENT_FAILED", awaitTerminal(ticketId, student).path("failureReason").asText());
        assertEquals(1, available(eventId));
        assertEquals(200, callback(sandbox.token(ticketId)));
        assertEquals("1", stack.sql("payment", "SELECT count(*) FROM payment WHERE ticket_id = ?", ticketId));
    }

    @Test
    @Order(15)
    @DisplayName("Ücretsiz bilet Sandbox formu açılmadan onaylanır")
    void freeTicketConfirmsWithoutAProviderCheckout() throws Exception {
        Map<String, Object> request = new java.util.LinkedHashMap<>(eventRequest(1));
        request.put("amountMinor", 0);
        ApiResponse event = stack.post("/api/v1/events/create", admin, request, null);
        assertEquals(201, event.code());
        long eventId = event.body().path("event").path("id").asLong();
        long ticketId = createTicket(eventId, student, UUID.randomUUID().toString());
        assertEquals("CONFIRMED", awaitTerminal(ticketId, student).path("state").asText());
        assertEquals(0, available(eventId));
        assertEquals(409, stack.post("/api/v1/payments/checkout", student, Map.of("ticketId", ticketId), null).code());
    }

    private JsonNode awaitState(long ticketId, String expected) throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (System.nanoTime() < deadline) {
            JsonNode ticket = stack.post("/api/v1/tickets/get", student, Map.of("ticketId", ticketId), null).body().path("ticket");
            if (expected.equals(ticket.path("state").asText())) return ticket;
            Thread.sleep(200);
        }
        return fail("Ticket did not reach " + expected);
    }

    private ApiResponse awaitCheckout(long ticketId) throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (System.nanoTime() < deadline) {
            ApiResponse response = stack.post("/api/v1/payments/checkout", student, Map.of("ticketId", ticketId), null);
            if (response.code() == 200) return response;
            assertEquals(404, response.code(), response.body().toString());
            Thread.sleep(200);
        }
        return fail("Checkout command was not persisted.");
    }

    private int callback(String token) throws Exception {
        java.net.http.HttpRequest request = java.net.http.HttpRequest.newBuilder(
                java.net.URI.create("http://127.0.0.1:18080/api/v1/payments/callback"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(java.net.http.HttpRequest.BodyPublishers.ofString("token=" + token)).build();
        return java.net.http.HttpClient.newHttpClient().send(request, java.net.http.HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private String register() throws Exception {
        String email = "it-" + UUID.randomUUID() + "@example.com";
        ApiResponse response = stack.post("/api/v1/auth/register", null,
                Map.of("email", email, "password", "test-password"), null);
        assertEquals(201, response.code());
        assertEquals("SUCCESS", response.body().path("status").asText());
        return email;
    }

    private String login(String email) throws Exception {
        ApiResponse response = stack.post("/api/v1/auth/login", null,
                Map.of("email", email, "password", "test-password"), null);
        assertEquals(200, response.code());
        assertTrue(response.body().hasNonNull("accessToken"));
        assertNotNull(response.correlationId());
        UUID.fromString(response.correlationId());
        return response.body().path("accessToken").asText();
    }

    private Map<String, Object> eventRequest(int capacity) {
        return Map.of("title", "Backend integration " + UUID.randomUUID(), "location", "Test Hall",
                "startsAt", Instant.now().plus(Duration.ofDays(7)).toString(), "capacity", capacity,
                "amountMinor", 2500, "currency", "TRY");
    }

    private long createEvent(int capacity) throws Exception {
        ApiResponse response = stack.post("/api/v1/events/create", admin, eventRequest(capacity), null);
        assertEquals(201, response.code());
        return response.body().path("event").path("id").asLong();
    }

    private long createTicket(long eventId, String token, String key) throws Exception {
        ApiResponse response = stack.post("/api/v1/tickets/create", token, Map.of("eventId", eventId), key);
        assertTrue(response.code() == 200 || response.code() == 202, "Unexpected create status: " + response.code());
        long ticketId = response.body().path("ticket").path("id").asLong();
        assertTrue(ticketId > 0);
        return ticketId;
    }

    private int available(long eventId) throws Exception {
        ApiResponse response = stack.post("/api/v1/events/get", student, Map.of("eventId", eventId), null);
        assertEquals(200, response.code());
        return response.body().path("event").path("availableCapacity").asInt();
    }

    private JsonNode awaitTerminal(long ticketId, String token) throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(60).toNanos();
        String state = "unknown";
        while (System.nanoTime() < deadline) {
            ApiResponse response = stack.post("/api/v1/tickets/get", token, Map.of("ticketId", ticketId), null);
            assertEquals(200, response.code());
            JsonNode ticket = response.body().path("ticket");
            state = ticket.path("state").asText();
            if ("CONFIRMED".equals(state) || "FAILED".equals(state)) {
                return ticket;
            }
            Thread.sleep(200);
        }
        return fail("Ticket " + ticketId + " did not finish; last state=" + state);
    }

    private List<Long> concurrently(List<Callable<Long>> requests) throws Exception {
        CountDownLatch ready = new CountDownLatch(requests.size());
        CountDownLatch start = new CountDownLatch(1);
        try (java.util.concurrent.ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<Long>> futures = new ArrayList<>();
            for (Callable<Long> request : requests) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    if (!start.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Concurrent request start timed out.");
                    }
                    return request.call();
                }));
            }
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            List<Long> answers = new ArrayList<>();
            for (Future<Long> future : futures) {
                answers.add(future.get(30, TimeUnit.SECONDS));
            }
            return answers;
        } finally {
            start.countDown();
        }
    }
}
