package com.najda.ambulancedispatch.client;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Petit serveur HTTP local pour les tests : joue le rôle de Keycloak (/token)
 * et de Patient Service (toutes les autres adresses), et enregistre les requêtes reçues.
 */
class FakeHttpServer implements AutoCloseable {

    final List<String> tokenRequests = new CopyOnWriteArrayList<>();
    final List<String> authorizations = new CopyOnWriteArrayList<>();

    volatile int tokenStatus = 200;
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
            List<String> authHeaders = exchange.getRequestHeaders().get("Authorization");
            if (authHeaders == null || authHeaders.isEmpty()) {
                authorizations.add("aucun");
            } else {
                authorizations.add(String.join(", ", authHeaders));
            }
            String path = exchange.getRequestURI().getPath();
            if (path.startsWith("/api/hospitals")) {
                respond(exchange, 200, "{\"id\":1,\"name\":\"CHU Charles Nicolle\",\"latitude\":36.7986,\"longitude\":10.1583,\"emergencyService\":true}");
            } else {
                respond(exchange, 200, "{\"id\":10,\"prenom\":\"Ahmed\",\"nom\":\"Ben Ali\",\"telephone\":\"+21620000000\"}");
            }
        });
        server.start();
    }

    private static void respond(HttpExchange exchange, int status, String json) throws IOException {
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
