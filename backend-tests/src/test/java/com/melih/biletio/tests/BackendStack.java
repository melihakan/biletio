package com.melih.biletio.tests;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.NewTopic;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

final class BackendStack implements AutoCloseable {

    private final Path root = Path.of(System.getProperty("biletio.root")).toAbsolutePath();
    private final Path output = root.resolve("backend-tests/target");
    private final Map<String, Process> processes = new LinkedHashMap<>();
    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private List<String> compose;
    private boolean infrastructureStarted;
    private String paymentProvider = "SIMULATION";

    void start() throws Exception {
        Files.createDirectories(output.resolve("service-logs"));
        for (int port : List.of(18080, 18081, 18082, 18083, 18084, 15433, 15434, 15435, 15436, 19092)) {
            try (ServerSocket socket = new ServerSocket()) {
                socket.bind(new InetSocketAddress("127.0.0.1", port));
            }
        }
        for (String name : List.of("infrastructure", "identity-service", "event-service", "ticket-service", "payment-service", "api-gateway")) {
            Files.writeString(output.resolve("service-logs/" + name + ".log"), "");
        }
        try {
            Process probe = new ProcessBuilder("docker", "compose", "version").start();
            compose = probe.waitFor(10, TimeUnit.SECONDS) && probe.exitValue() == 0
                    ? List.of("docker", "compose") : List.of("docker-compose");
        } catch (IOException ex) {
            compose = List.of("docker-compose");
        }
        infrastructureStarted = true;
        runCompose("up", "-d", "--wait", "--wait-timeout", "120", "--renew-anon-volumes");
        try (AdminClient admin = AdminClient.create(Map.of("bootstrap.servers", "127.0.0.1:19092"))) {
            List<NewTopic> topics = List.of(
                    new NewTopic("biletio.capacity.commands.v1", 4, (short) 1),
                    new NewTopic("biletio.payment.commands.v1", 4, (short) 1),
                    new NewTopic("biletio.ticket.purchase-results.v1", 4, (short) 1),
                    new NewTopic("biletio.ticket.confirmed.v1", 4, (short) 1));
            admin.createTopics(topics).all().get(30, TimeUnit.SECONDS);
        }
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair keys = generator.generateKeyPair();
        Files.createDirectories(output.resolve("keys"));
        writePem("PRIVATE KEY", keys.getPrivate().getEncoded(), output.resolve("keys/private.pem"));
        writePem("PUBLIC KEY", keys.getPublic().getEncoded(), output.resolve("keys/public.pem"));
        startService("identity-service", 18081, 15433, "identity", "SUCCEEDED");
        startService("event-service", 18082, 15434, "event", "SUCCEEDED");
        startService("ticket-service", 18083, 15435, "ticket", "SUCCEEDED");
        startService("payment-service", 18084, 15436, "payment", "SUCCEEDED");
        startService("api-gateway", 18080, 0, null, "SUCCEEDED");
        for (Map.Entry<String, Process> service : processes.entrySet()) {
            int port = switch (service.getKey()) {
                case "identity-service" -> 18081;
                case "event-service" -> 18082;
                case "ticket-service" -> 18083;
                case "payment-service" -> 18084;
                default -> 18080;
            };
            awaitHealth(service.getKey(), port);
        }
    }

    void restartSandboxPayment() throws Exception {
        paymentProvider = "IYZICO";
        restartPayment("SUCCEEDED");
    }

    void restartPayment(String outcome) throws Exception {
        stopService("payment-service");
        startService("payment-service", 18084, 15436, "payment", outcome);
        awaitHealth("payment-service", 18084);
    }

    private void startService(String module, int port, int databasePort, String database, String outcome)
            throws IOException {
        Path jar = root.resolve(module + "/target/" + module + "-" + System.getProperty("biletio.version") + ".jar");
        if (!Files.isRegularFile(jar)) {
            throw new IllegalStateException("Executable JAR missing: " + jar + ". Run the profile from the project root.");
        }
        List<String> command = new ArrayList<>(List.of(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-Xms64m", "-Xmx256m", "-jar", jar.toString(),
                "--server.address=127.0.0.1", "--server.port=" + port,
                "--logging.config=" + output.resolve("test-classes/logback-console.xml").toUri(),
                "--spring.security.oauth2.resourceserver.jwt.public-key-location=" + output.resolve("keys/public.pem").toUri(),
                "--biletio.security.jwt.public-key=" + output.resolve("keys/public.pem").toUri(),
                "--biletio.security.jwt.private-key=" + output.resolve("keys/private.pem").toUri(),
                "--biletio.identity.url=http://127.0.0.1:18081",
                "--biletio.notification.enabled=false", "--spring.kafka.bootstrap-servers=127.0.0.1:19092",
                "--spring.kafka.listener.concurrency=4", "--spring.datasource.hikari.maximum-pool-size=4",
                "--biletio.payment.provider=" + paymentProvider,
                "--biletio.payment.iyzico.base-url=http://127.0.0.1:18100",
                "--biletio.payment.iyzico.api-key=test-key", "--biletio.payment.iyzico.secret-key=test-secret",
                "--biletio.payment.simulation-outcome=" + outcome));
        if (database != null) {
            command.add("--spring.datasource.url=jdbc:postgresql://127.0.0.1:" + databasePort + "/biletio_" + database);
            command.add("--spring.datasource.username=" + database + "_service");
            command.add("--spring.datasource.password=backend_test");
        }
        ProcessBuilder builder = new ProcessBuilder(command).directory(root.toFile()).redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.appendTo(output.resolve("service-logs/" + module + ".log").toFile()));
        builder.environment().put("IDENTITY_SERVICE_URL", "http://127.0.0.1:18081");
        builder.environment().put("EVENT_SERVICE_URL", "http://127.0.0.1:18082");
        builder.environment().put("TICKET_SERVICE_URL", "http://127.0.0.1:18083");
        builder.environment().put("PAYMENT_SERVICE_URL", "http://127.0.0.1:18084");
        processes.put(module, builder.start());
    }

    private void awaitHealth(String module, int port) throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(120).toNanos();
        while (System.nanoTime() < deadline) {
            if (!processes.get(module).isAlive()) {
                throw new IllegalStateException(module + " stopped; inspect backend-tests/target/service-logs.");
            }
            try {
                HttpResponse<String> response = client.send(HttpRequest.newBuilder(
                                URI.create("http://127.0.0.1:" + port + "/actuator/health"))
                        .timeout(Duration.ofSeconds(2)).GET().build(), HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() == 200 && "UP".equals(mapper.readTree(response.body()).path("status").asText())) {
                    return;
                }
            } catch (IOException ex) {
            }
            Thread.sleep(250);
        }
        throw new IllegalStateException(module + " did not become healthy; inspect backend-tests/target/service-logs.");
    }

    ApiResponse post(String path, String token, Object body, String key) throws Exception {
        return post(18080, path, token, mapper.writeValueAsString(body), key);
    }

    ApiResponse post(int port, String path, String token, String body, String key) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(15)).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (key != null) {
            request.header("Idempotency-Key", key);
        }
        HttpResponse<String> response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        JsonNode answer = response.body().isBlank() ? mapper.createObjectNode() : mapper.readTree(response.body());
        return new ApiResponse(response.statusCode(), answer,
                response.headers().firstValue("X-Correlation-ID").orElse(null));
    }

    String sql(String database, String sql, Object... parameters) throws Exception {
        int port = switch (database) {
            case "identity" -> 15433;
            case "event" -> 15434;
            case "ticket" -> 15435;
            case "payment" -> 15436;
            default -> throw new IllegalArgumentException("Unknown test database");
        };
        try (Connection connection = DriverManager.getConnection(
                "jdbc:postgresql://127.0.0.1:" + port + "/biletio_" + database, database + "_service", "backend_test");
                PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int index = 0; index < parameters.length; index++) {
                statement.setObject(index + 1, parameters[index]);
            }
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) {
                    throw new IllegalStateException("Expected a database result for test assertion.");
                }
                return rows.getString(1);
            }
        }
    }

    private void writePem(String type, byte[] content, Path path) throws IOException {
        String encoded = Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(content);
        Files.writeString(path, "-----BEGIN " + type + "-----\n" + encoded + "\n-----END " + type + "-----\n",
                StandardCharsets.US_ASCII);
    }

    private void runCompose(String... arguments) throws Exception {
        List<String> command = new ArrayList<>(compose);
        command.addAll(List.of("-p", "biletio-backend-tests", "-f", root.resolve("backend-tests/compose.yaml").toString()));
        command.addAll(List.of(arguments));
        Process process = new ProcessBuilder(command).directory(root.toFile()).redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.appendTo(output.resolve("service-logs/infrastructure.log").toFile()))
                .start();
        if (!process.waitFor(180, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new IllegalStateException("Test Compose command timed out.");
        }
        if (process.exitValue() != 0) {
            throw new IllegalStateException("Test Compose command failed; inspect backend-tests/target/service-logs/infrastructure.log.");
        }
    }

    private void stopService(String name) throws InterruptedException {
        Process process = processes.remove(name);
        if (process != null) {
            process.destroy();
            if (!process.waitFor(15, TimeUnit.SECONDS)) {
                process.destroyForcibly().waitFor(5, TimeUnit.SECONDS);
            }
        }
    }

    @Override
    public void close() throws Exception {
        try {
            for (String name : new ArrayList<>(processes.keySet()).reversed()) {
                stopService(name);
            }
        } finally {
            client.close();
            if (infrastructureStarted) {
                infrastructureStarted = false;
                try {
                    runCompose("logs", "--no-color");
                } finally {
                    runCompose("down", "--volumes", "--remove-orphans");
                }
            }
        }
    }

    record ApiResponse(int code, JsonNode body, String correlationId) {
    }
}
