package br.edu.ifce.sd.blockchain.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.edu.ifce.sd.blockchain.config.NodeProperties;
import br.edu.ifce.sd.blockchain.config.NodeRole;
import br.edu.ifce.sd.blockchain.model.Block;
import br.edu.ifce.sd.blockchain.model.BlockData;
import br.edu.ifce.sd.blockchain.model.GenesisBlock;
import br.edu.ifce.sd.blockchain.service.HashService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

class ChainRepositoryTest {

    @TempDir
    Path tempDir;

    private final ObjectMapper objectMapper = Jackson2ObjectMapperBuilder.json().build();
    private final HashService hashService = new HashService();
    private Path dataDir;
    private ChainRepository repository;

    @BeforeEach
    void setUp() {
        dataDir = tempDir.resolve("data");
        repository = newRepository();
        repository.initialize();
    }

    private ChainRepository newRepository() {
        NodeProperties props = new NodeProperties("n1", NodeRole.COORDINATOR, null, List.of(),
                dataDir.toString(), 1000, 1000);
        return new ChainRepository(props, objectMapper);
    }

    private Block nextBlock(Block previous, String imovelId) {
        return hashService.seal(previous.index() + 1, Instant.parse("2026-05-01T10:00:00Z"),
                BlockData.cadastro(imovelId, "Rua A", "Maria"), previous.hash());
    }

    @Test
    void inicializacaoCriaArquivoComGenese() {
        assertThat(repository.getChainFile()).exists();
        assertThat(repository.findAll()).containsExactly(GenesisBlock.get());
    }

    @Test
    void inicializacaoNaoSobrescreveArquivoExistente() {
        Block b1 = nextBlock(GenesisBlock.get(), "IMV-1");
        repository.append(b1);

        ChainRepository reaberto = newRepository();
        reaberto.initialize();

        assertThat(reaberto.findAll()).containsExactly(GenesisBlock.get(), b1);
    }

    @Test
    void appendPersisteEPreservaHashes() {
        Block b1 = nextBlock(GenesisBlock.get(), "IMV-1");
        Block b2 = nextBlock(b1, "IMV-2");
        repository.append(b1);
        repository.append(b2);

        List<Block> chain = repository.findAll();
        assertThat(chain).containsExactly(GenesisBlock.get(), b1, b2);
        assertThat(chain).allMatch(hashService::hasValidHash);
        assertThat(repository.findLast()).isEqualTo(b2);
    }

    @Test
    void saveSubstituiCadeiaSemDeixarTemporarios() throws IOException {
        Block b1 = nextBlock(GenesisBlock.get(), "IMV-1");
        repository.save(List.of(GenesisBlock.get(), b1));

        assertThat(repository.findAll()).containsExactly(GenesisBlock.get(), b1);
        try (Stream<Path> files = Files.list(dataDir)) {
            assertThat(files.map(p -> p.getFileName().toString())).containsExactly("chain.json");
        }
    }

    @Test
    void leituraRefleteAlteracaoManualNoDisco() throws IOException {
        Block b1 = nextBlock(GenesisBlock.get(), "IMV-1");
        repository.append(b1);

        Path file = repository.getChainFile();
        Files.writeString(file, Files.readString(file).replace("\"Maria\"", "\"Fraudador\""));

        Block lido = repository.findAll().get(1);
        assertThat(lido.data().proprietario()).isEqualTo("Fraudador");
        assertThat(lido.hash()).isEqualTo(b1.hash());
        assertThat(hashService.hasValidHash(lido)).isFalse();
    }

    @Test
    void arquivoMalformadoGeraChainStorageException() throws IOException {
        Files.writeString(repository.getChainFile(), "{ isso não é json");

        assertThatThrownBy(repository::findAll).isInstanceOf(ChainStorageException.class);
    }
}
