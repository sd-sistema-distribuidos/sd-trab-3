package br.edu.ifce.sd.web.blockchain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.edu.ifce.sd.web.config.WebProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.ServerSocket;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.web.client.RestClient;

class BlockchainClientTest {

    private static final String GENESIS_JSON = """
            {"index":0,"timestamp":"2026-01-01T00:00:00Z","data":null,
             "previousHash":"0000000000000000000000000000000000000000000000000000000000000000","hash":"g"}""";
    private static final String BLOCK1_JSON = """
            {"index":1,"timestamp":"2026-05-01T10:00:00.123Z",
             "data":{"operacao":"CADASTRO","imovelId":"IMV-1","endereco":"Rua A","proprietario":"Maria"},
             "previousHash":"g","hash":"h1"}""";
    private static final String CHAIN_JSON = "[" + GENESIS_JSON + "," + BLOCK1_JSON + "]";
    private static final BlockData DATA = new BlockData(Operacao.CADASTRO, "IMV-1", "Rua A", "Maria", null);

    private final ObjectMapper objectMapper = Jackson2ObjectMapperBuilder.json().build();
    private FakeNode coordinator;
    private FakeNode replica2;
    private FakeNode replica3;

    @BeforeEach
    void setUp() {
        coordinator = new FakeNode();
        replica2 = new FakeNode();
        replica3 = new FakeNode();
    }

    @AfterEach
    void tearDown() {
        coordinator.close();
        replica2.close();
        replica3.close();
    }

    private BlockchainClient client(String coordinatorUrl, String... nodes) {
        WebProperties props = new WebProperties("WEB-01", coordinatorUrl, List.of(nodes), 300);
        return new BlockchainClient(RestClient.builder(), objectMapper, props);
    }

    private BlockchainClient client() {
        return client(coordinator.url(), coordinator.url(), replica2.url(), replica3.url());
    }

    // ---------------------------------------------------------------- leituras

    @Test
    void ordemDeLeituraComecaPeloCoordenadorSemDuplicar() {
        BlockchainClient c = client(coordinator.url() + "/", replica2.url(), coordinator.url(), replica3.url());

        assertThat(c.getNodes()).containsExactly(coordinator.url(), replica2.url(), replica3.url());
    }

    @Test
    void leituraNoCoordenadorQuandoDisponivel() {
        coordinator.chainResponse = new FakeNode.Response(200, CHAIN_JSON, 0);

        ChainSnapshot snap = client().getChain();

        assertThat(snap.nodeUrl()).isEqualTo(coordinator.url());
        assertThat(snap.blocks()).hasSize(2);
        Block b1 = snap.blocks().get(1);
        assertThat(b1.timestamp()).isEqualTo(Instant.parse("2026-05-01T10:00:00.123Z"));
        assertThat(b1.data()).isEqualTo(DATA);
        assertThat(snap.blocks().get(0).data()).isNull();
        assertThat(replica2.requests).isEmpty();
    }

    @Test
    void failoverQuandoCoordenadorRecusaConexao() throws IOException {
        replica2.chainResponse = new FakeNode.Response(200, CHAIN_JSON, 0);

        ChainSnapshot snap = client(closedPortUrl(), closedPortUrl(), replica2.url(), replica3.url()).getChain();

        assertThat(snap.nodeUrl()).isEqualTo(replica2.url());
        assertThat(snap.blocks()).hasSize(2);
        assertThat(replica3.requests).isEmpty();
    }

    @Test
    void failoverQuandoCoordenadorDemoraMaisQueOTimeout() {
        coordinator.chainResponse = new FakeNode.Response(200, CHAIN_JSON, 1_000);
        replica2.chainResponse = new FakeNode.Response(200, "[" + GENESIS_JSON + "]", 0);

        ChainSnapshot snap = client().getChain();

        assertThat(snap.nodeUrl()).isEqualTo(replica2.url());
        assertThat(snap.blocks()).hasSize(1);
    }

    @Test
    void failoverQuandoNoRespondeErro() {
        coordinator.chainResponse = new FakeNode.Response(500, "{\"error\":\"falha ao ler\"}", 0);
        replica2.chainResponse = new FakeNode.Response(500, "{}", 0);
        replica3.chainResponse = new FakeNode.Response(200, CHAIN_JSON, 0);

        assertThat(client().getChain().nodeUrl()).isEqualTo(replica3.url());
    }

    @Test
    void nenhumNoDisponivelBloqueiaConsulta() throws IOException {
        String down = closedPortUrl();

        assertThatThrownBy(() -> client(down, down).getChain())
                .isInstanceOf(BlockchainUnavailableException.class);
    }

    // ---------------------------------------------------------------- escritas

    @Test
    void escritaVaiSempreAoCoordenador() throws Exception {
        coordinator.blocksResponse = new FakeNode.Response(201,
                "{\"block\":" + BLOCK1_JSON + ",\"confirmations\":2,\"confirmedBy\":[\"blockchain2\"]}", 0);

        WriteResult r = client().write(DATA);

        assertThat(r.confirmations()).isEqualTo(2);
        assertThat(r.confirmedBy()).containsExactly("blockchain2");
        assertThat(r.block().data()).isEqualTo(DATA);
        assertThat(coordinator.requests).containsExactly("POST /api/blocks");
        assertThat(objectMapper.readValue(coordinator.lastBody, BlockData.class)).isEqualTo(DATA);
        assertThat(coordinator.lastBody).doesNotContain("proprietarioAnterior");
        assertThat(replica2.requests).isEmpty();
        assertThat(replica3.requests).isEmpty();
    }

    @Test
    void escritaEsperaOCoordenadorAlemDoTimeoutDeLeitura() {
        // O coordenador pode levar ~2 × timeout esperando uma réplica fora do ar e,
        // ainda assim, confirmar o bloco: a aplicação web não pode desistir antes.
        coordinator.blocksResponse = new FakeNode.Response(201,
                "{\"block\":" + BLOCK1_JSON + ",\"confirmations\":2,\"confirmedBy\":[\"blockchain2\"]}", 700);

        WriteResult r = client().write(DATA);

        assertThat(r.confirmations()).isEqualTo(2);
    }

    @Test
    void timeoutDeEscritaCobreAEsperaDoCoordenador() {
        int timeout = 2000;
        long esperaMaximaDoCoordenador = 2L * timeout + 500;
        assertThat(BlockchainClient.writeTimeout(timeout).toMillis()).isGreaterThan(esperaMaximaDoCoordenador);
    }

    @Test
    void respostas503ViramEscritaBloqueada() {
        coordinator.blocksResponse = new FakeNode.Response(503,
                "{\"error\":\"Escrita bloqueada: nenhuma réplica confirmou o bloco\"}", 0);

        assertThatThrownBy(() -> client().write(DATA))
                .isInstanceOf(WriteBlockedException.class)
                .hasMessageContaining("nenhuma réplica confirmou");
    }

    @Test
    void coordenadorForaDoArBloqueiaEscritaSemTentarReplicas() throws IOException {
        String down = closedPortUrl();

        assertThatThrownBy(() -> client(down, down, replica2.url()).write(DATA))
                .isInstanceOf(WriteBlockedException.class)
                .hasMessageContaining("coordenador indisponível");
        assertThat(replica2.requests).isEmpty();
    }

    @Test
    void erro4xxDoNoEhRepassado() {
        coordinator.blocksResponse = new FakeNode.Response(409, "{\"error\":\"Escrita permitida apenas no coordenador\"}", 0);

        assertThatThrownBy(() -> client().write(DATA))
                .isInstanceOf(BlockchainRequestException.class)
                .hasMessage("Escrita permitida apenas no coordenador")
                .extracting(e -> ((BlockchainRequestException) e).getStatus()).isEqualTo(409);
    }

    // ---------------------------------------------------------------- consultas por nó

    @Test
    void statusDeUmNoEspecifico() {
        replica2.statusResponse = new FakeNode.Response(200,
                "{\"nodeId\":\"blockchain2\",\"role\":\"REPLICA\",\"height\":3,\"lastHash\":\"h3\",\"valid\":true}", 0);

        assertThat(client().getStatus(replica2.url()))
                .contains(new NodeStatus("blockchain2", "REPLICA", 3L, "h3", true));
        assertThat(coordinator.requests).isEmpty();
    }

    @Test
    void validacaoDeUmNoEspecifico() {
        coordinator.validateResponse = new FakeNode.Response(200,
                "{\"valid\":false,\"invalidBlockIndex\":2,\"reason\":\"hash não confere\"}", 0);

        assertThat(client().validate(coordinator.url()))
                .contains(new ValidationResult(false, 2L, "hash não confere"));
        assertThat(coordinator.requests).containsExactly("GET /api/chain/validate");
    }

    @Test
    void noForaDoArOuComErroFicaVazio() throws IOException {
        assertThat(client().getStatus(closedPortUrl())).isEmpty();
        assertThat(client().validate(replica3.url())).isEmpty(); // responde 500
    }

    private static String closedPortUrl() throws IOException {
        try (ServerSocket s = new ServerSocket(0)) {
            return "http://localhost:" + s.getLocalPort();
        }
    }
}
