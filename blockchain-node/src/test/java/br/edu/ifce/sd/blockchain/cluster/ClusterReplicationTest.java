package br.edu.ifce.sd.blockchain.cluster;

import static org.assertj.core.api.Assertions.assertThat;

import br.edu.ifce.sd.blockchain.BlockchainNodeApplication;
import br.edu.ifce.sd.blockchain.model.BlockData;
import java.io.IOException;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;

/** Sobe coordenador + 2 réplicas reais (HTTP em portas locais) e testa RD04/RD05/RD06. */
class ClusterReplicationTest {

    @TempDir
    Path tmp;

    private final int[] ports = new int[3];
    private final ConfigurableApplicationContext[] nodes = new ConfigurableApplicationContext[3];
    private final RestClient http = RestClient.builder()
            .defaultStatusHandler(HttpStatusCode::isError, (req, res) -> { })
            .build();

    @BeforeEach
    void startCluster() throws IOException {
        for (int i = 0; i < 3; i++) {
            ports[i] = freePort();
        }
        start(1);
        start(2);
        start(0);
    }

    @AfterEach
    void stopCluster() {
        for (int i = 0; i < 3; i++) {
            stop(i);
        }
    }

    @Test
    void escritaConfirmadaPorTodosEReplicada() {
        ResponseEntity<Map<String, Object>> r = write(0, "IMV-1");

        assertThat(r.getStatusCode().value()).isEqualTo(201);
        assertThat(r.getBody()).containsEntry("confirmations", 3);
        for (int i = 0; i < 3; i++) {
            assertThat(chain(i)).hasSize(2);
            assertThat(status(i)).containsEntry("height", 1).containsEntry("valid", true);
        }
        assertThat(status(1).get("lastHash")).isEqualTo(status(0).get("lastHash"));
    }

    @Test
    void escritaEmReplicaRetorna409() {
        assertThat(write(1, "IMV-1").getStatusCode().value()).isEqualTo(409);
        assertThat(chain(0)).hasSize(1);
    }

    @Test
    void comUmaReplicaForaEscritaContinuaPermitida() {
        stop(2);

        ResponseEntity<Map<String, Object>> r = write(0, "IMV-1");

        assertThat(r.getStatusCode().value()).isEqualTo(201);
        assertThat(r.getBody()).containsEntry("confirmations", 2);
        assertThat(chain(0)).hasSize(2);
        assertThat(chain(1)).hasSize(2);
    }

    @Test
    void apenasCoordenadorBloqueiaEscritaENaoExpoeBloco() {
        stop(1);
        stop(2);

        ResponseEntity<Map<String, Object>> r = write(0, "IMV-1");

        assertThat(r.getStatusCode().value()).isEqualTo(503);
        assertThat(chain(0)).hasSize(1);
        assertThat(status(0)).containsEntry("height", 0);
    }

    @Test
    void replicaQueVoltaSincronizaNaInicializacao() {
        stop(2);
        write(0, "IMV-1");
        write(0, "IMV-2");

        start(2);

        assertThat(chain(2)).isEqualTo(chain(0)).hasSize(3);
        assertThat(write(0, "IMV-3").getBody()).containsEntry("confirmations", 3);
        assertThat(chain(2)).isEqualTo(chain(0)).hasSize(4);
    }

    @Test
    void replicaSincronizaPeriodicamenteQuandoCoordenadorVolta() throws InterruptedException {
        stop(2);
        write(0, "IMV-1");
        write(0, "IMV-2");
        stop(0);

        start(2, "--node.sync-interval-ms=200");
        assertThat(chain(2)).hasSize(1);

        start(0);
        awaitChainSize(2, 3);
        assertThat(chain(2)).isEqualTo(chain(0));
    }

    @Test
    void replicaComArquivoAdulteradoEhReparadaPelaSincronizacao() throws Exception {
        write(0, "IMV-1");
        stop(2);
        Path file = tmp.resolve("blockchain3").resolve("chain.json");
        Files.writeString(file, Files.readString(file).replace("\"Maria\"", "\"Fraudador\""));

        start(2);

        assertThat(status(2)).containsEntry("valid", true);
        assertThat(chain(2)).isEqualTo(chain(0));
    }

    // ------------------------------------------------------------------ helpers

    private void start(int i, String... extraArgs) {
        String id = "blockchain" + (i + 1);
        List<String> peers = java.util.stream.IntStream.range(0, 3).filter(j -> j != i)
                .mapToObj(this::url).toList();
        List<String> args = new java.util.ArrayList<>(List.of(
                "--server.port=" + ports[i],
                "--node.id=" + id,
                "--node.role=" + (i == 0 ? "COORDINATOR" : "REPLICA"),
                "--node.coordinator-url=" + url(0),
                "--node.peers=" + String.join(",", peers),
                "--node.data-dir=" + tmp.resolve(id),
                "--node.http-timeout-ms=1000",
                "--spring.main.banner-mode=off"));
        args.addAll(List.of(extraArgs));
        nodes[i] = new SpringApplicationBuilder(BlockchainNodeApplication.class).run(args.toArray(String[]::new));
    }

    private void stop(int i) {
        if (nodes[i] != null) {
            nodes[i].close();
            nodes[i] = null;
        }
    }

    private String url(int i) {
        return "http://localhost:" + ports[i];
    }

    private ResponseEntity<Map<String, Object>> write(int node, String imovelId) {
        return http.post().uri(url(node) + "/api/blocks")
                .body(BlockData.cadastro(imovelId, "Rua " + imovelId, "Maria"))
                .retrieve()
                .toEntity(new ParameterizedTypeReference<>() { });
    }

    private List<Map<String, Object>> chain(int node) {
        return http.get().uri(url(node) + "/api/chain").retrieve().body(new ParameterizedTypeReference<>() { });
    }

    private Map<String, Object> status(int node) {
        return http.get().uri(url(node) + "/api/status").retrieve().body(new ParameterizedTypeReference<>() { });
    }

    private void awaitChainSize(int node, int size) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 10_000;
        while (chain(node).size() != size && System.currentTimeMillis() < deadline) {
            Thread.sleep(100);
        }
        assertThat(chain(node)).hasSize(size);
    }

    private static int freePort() throws IOException {
        try (ServerSocket s = new ServerSocket(0)) {
            return s.getLocalPort();
        }
    }
}
