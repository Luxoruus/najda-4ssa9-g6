package com.najda.hospital_service.client;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Petit serveur HTTP local pour les tests : il joue le rôle de Keycloak (/token)
 * et de Health Monitoring (toutes les autres adresses), et note ce qu'il reçoit.
 */
class FakeHttpServer implements AutoCloseable {

    // Corps des demandes de jeton
    final List<String> tokenRequests = new CopyOnWriteArrayList<>();
    // En-tête Authorization des autres appels ("aucun" s'il est absent)
    final List<String> authorizations = new CopyOnWriteArrayList<>();

    // Réponse de /token, modifiable par chaque test
    volatile int tokenStatus = 200;
    // Durée de vie des jetons, en secondes. Les jetons s'appellent jeton-1, jeton-2...
    volatile int expiresIn = 300;

    private final HttpServer server;

    FakeHttpServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/token", exchange -> {
            tokenRequests.add(exchange.getRequestMethod() + " "
                    + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange, tokenStatus, "{\"access_token\":\"jeton-" + tokenRequests.size()
                    + "\",\"expires_in\":" + expiresIn + ",\"token_type\":\"Bearer\"}");
        });
        server.createContext("/", exchange -> {
            String authorization = exchange.getRequestHeaders().getFirst("Authorization");
            authorizations.add(authorization == null ? "aucun" : authorization);
            respond(exchange, 200, "{\"patientId\":10,\"heartRate\":128,\"spo2\":89}");
        });
        server.start();
    }

    private static void respond(com.sun.net.httpserver.HttpExchange exchange, int status, String json)
            throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }

    String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
