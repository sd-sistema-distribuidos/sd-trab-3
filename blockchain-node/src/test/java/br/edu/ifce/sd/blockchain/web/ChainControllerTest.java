package br.edu.ifce.sd.blockchain.web;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.edu.ifce.sd.blockchain.model.Block;
import br.edu.ifce.sd.blockchain.model.BlockData;
import br.edu.ifce.sd.blockchain.model.GenesisBlock;
import br.edu.ifce.sd.blockchain.repository.ChainRepository;
import br.edu.ifce.sd.blockchain.service.HashService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ChainControllerTest {

    @TempDir
    static Path dataDir;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("node.data-dir", dataDir::toString);
        registry.add("node.id", () -> "blockchain-test");
        registry.add("node.role", () -> "COORDINATOR");
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    ChainRepository repository;

    @Autowired
    HashService hashService;

    private Block b1;

    @BeforeEach
    void setUp() {
        b1 = hashService.seal(1, Instant.parse("2026-05-01T10:00:00Z"),
                BlockData.cadastro("IMV-1", "Rua A", "Maria"), GenesisBlock.get().hash());
        repository.save(List.of(GenesisBlock.get(), b1));
    }

    @Test
    void chainRetornaCadeiaCompleta() throws Exception {
        mvc.perform(get("/api/chain"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].hash").value(GenesisBlock.get().hash()))
                .andExpect(jsonPath("$[1].data.proprietario").value("Maria"))
                .andExpect(jsonPath("$[1].timestamp").value("2026-05-01T10:00:00Z"));
    }

    @Test
    void validateRetornaValida() throws Exception {
        mvc.perform(get("/api/chain/validate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.invalidBlockIndex").value(nullValue()))
                .andExpect(jsonPath("$.reason").value(nullValue()));
    }

    @Test
    void statusRetornaDadosDoNo() throws Exception {
        mvc.perform(get("/api/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nodeId").value("blockchain-test"))
                .andExpect(jsonPath("$.role").value("COORDINATOR"))
                .andExpect(jsonPath("$.height").value(1))
                .andExpect(jsonPath("$.lastHash").value(b1.hash()))
                .andExpect(jsonPath("$.valid").value(true));
    }

    @Test
    void adulteracaoManualDoArquivoEhDetectada() throws Exception {
        Path file = repository.getChainFile();
        Files.writeString(file, Files.readString(file).replace("\"Maria\"", "\"Fraudador\""));

        mvc.perform(get("/api/chain/validate"))
                .andExpect(jsonPath("$.valid").value(false))
                .andExpect(jsonPath("$.invalidBlockIndex").value(1));
        mvc.perform(get("/api/status"))
                .andExpect(jsonPath("$.valid").value(false));
    }

    @Test
    void arquivoIlegivel() throws Exception {
        corrupt();

        mvc.perform(get("/api/chain"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error").exists());
        mvc.perform(get("/api/chain/validate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(false))
                .andExpect(jsonPath("$.invalidBlockIndex").value(nullValue()));
        mvc.perform(get("/api/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(false))
                .andExpect(jsonPath("$.height").value(nullValue()));
    }

    private void corrupt() throws IOException {
        Files.writeString(repository.getChainFile(), "{ corrompido");
    }
}
