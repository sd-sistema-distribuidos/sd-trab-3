package br.edu.ifce.sd.web.blockchain;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Nó da blockchain falso: servidor HTTP real com respostas configuráveis. */
class FakeNode implements AutoCloseable {

    record Response(int status, String body, long delayMs) {
    }

    private final HttpServer server;
    final List<String> requests = new CopyOnWriteArrayList<>();
    volatile String lastBody;
    volatile Response chainResponse = new Response(200, "[]", 0);
    volatile Response blocksResponse = new Response(500, "{}", 0);
    volatile Response statusResponse = new Response(500, "{}", 0);
    volatile Response validateResponse = new Response(500, "{}", 0);

    FakeNode() {
        try {
            server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        server.createContext("/api/chain", ex -> respond(ex, chainResponse));
        server.createContext("/api/blocks", ex -> respond(ex, blocksResponse));
        server.createContext("/api/status", ex -> respond(ex, statusResponse));
        server.createContext("/api/chain/validate", ex -> respond(ex, validateResponse));
        server.start();
    }

    String url() {
        return "http://localhost:" + server.getAddress().getPort();
    }

    private void respond(HttpExchange ex, Response r) throws IOException {
        requests.add(ex.getRequestMethod() + " " + ex.getRequestURI().getPath());
        lastBody = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        if (r.delayMs() > 0) {
            try {
                Thread.sleep(r.delayMs());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        byte[] bytes = r.body().getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json");
        ex.sendResponseHeaders(r.status(), bytes.length);
        ex.getResponseBody().write(bytes);
        ex.close();
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
