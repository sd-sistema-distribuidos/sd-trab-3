package br.edu.ifce.sd.web.cluster;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.edu.ifce.sd.web.api.ApiExceptionHandler;
import br.edu.ifce.sd.web.blockchain.Block;
import br.edu.ifce.sd.web.blockchain.BlockData;
import br.edu.ifce.sd.web.blockchain.BlockchainClient;
import br.edu.ifce.sd.web.blockchain.BlockchainUnavailableException;
import br.edu.ifce.sd.web.blockchain.ChainSnapshot;
import br.edu.ifce.sd.web.blockchain.NodeStatus;
import br.edu.ifce.sd.web.blockchain.Operacao;
import br.edu.ifce.sd.web.blockchain.ValidationResult;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(value = ClusterController.class, properties = "app.server-name=WEB-02")
@Import({ClusterService.class, ApiExceptionHandler.class})
class ClusterControllerTest {

    private static final String N1 = "http://blockchain1:8081";
    private static final String N2 = "http://blockchain2:8081";
    private static final String N3 = "http://blockchain3:8081";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    BlockchainClient client;

    @BeforeEach
    void setUp() {
        when(client.getNodes()).thenReturn(List.of(N1, N2, N3));
        when(client.getCoordinatorUrl()).thenReturn(N1);
    }

    // ------------------------------------------------------------------ RF05

    @Test
    void blockchainComDadosEHashes() throws Exception {
        Block genesis = new Block(0, Instant.parse("2026-01-01T00:00:00Z"), null, "0000", "g");
        Block b1 = new Block(1, Instant.parse("2026-05-01T10:00:00Z"),
                new BlockData(Operacao.CADASTRO, "IMV-1", "Rua A", "Maria", null), "g", "h1");
        when(client.getChain()).thenReturn(new ChainSnapshot(N2, List.of(genesis, b1)));

        mvc.perform(get("/api/blockchain"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Server-Name", "WEB-02"))
                .andExpect(jsonPath("$.servidor").value("WEB-02"))
                .andExpect(jsonPath("$.no").value(N2))
                .andExpect(jsonPath("$.altura").value(1))
                .andExpect(jsonPath("$.blocos.length()").value(2))
                .andExpect(jsonPath("$.blocos[1].hash").value("h1"))
                .andExpect(jsonPath("$.blocos[1].previousHash").value("g"))
                .andExpect(jsonPath("$.blocos[1].data.proprietario").value("Maria"));
    }

    @Test
    void blockchainSemNosEh503() throws Exception {
        when(client.getChain()).thenThrow(new BlockchainUnavailableException("Nenhum nó da blockchain disponível"));

        mvc.perform(get("/api/blockchain"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.servidor").value("WEB-02"));
    }

    // ------------------------------------------------------------------ RF06

    @Test
    void integridadeValidaQuandoTodosOsNosDisponiveisValidam() throws Exception {
        when(client.validate(N1)).thenReturn(Optional.of(new ValidationResult(true, null, null)));
        when(client.validate(N2)).thenReturn(Optional.of(new ValidationResult(true, null, null)));
        when(client.validate(N3)).thenReturn(Optional.empty());

        mvc.perform(get("/api/blockchain/integridade"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valida").value(true))
                .andExpect(jsonPath("$.nosVerificados").value(2))
                .andExpect(jsonPath("$.nos[0].no").value("blockchain1"))
                .andExpect(jsonPath("$.nos[2].disponivel").value(false))
                .andExpect(jsonPath("$.nos[2].valida").isEmpty());
    }

    @Test
    void integridadeInvalidaQuandoAlgumNoTemBlocoAdulterado() throws Exception {
        when(client.validate(N1)).thenReturn(Optional.of(
                new ValidationResult(false, 2L, "Hash do bloco 2 não confere com o conteúdo")));
        when(client.validate(N2)).thenReturn(Optional.of(new ValidationResult(true, null, null)));
        when(client.validate(N3)).thenReturn(Optional.of(new ValidationResult(true, null, null)));

        mvc.perform(get("/api/blockchain/integridade"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valida").value(false))
                .andExpect(jsonPath("$.nos[0].valida").value(false))
                .andExpect(jsonPath("$.nos[0].blocoInvalido").value(2))
                .andExpect(jsonPath("$.nos[0].motivo").value("Hash do bloco 2 não confere com o conteúdo"))
                .andExpect(jsonPath("$.nos[1].valida").value(true));
    }

    @Test
    void integridadeSemNenhumNoEh503() throws Exception {
        when(client.validate(org.mockito.ArgumentMatchers.anyString())).thenReturn(Optional.empty());

        mvc.perform(get("/api/blockchain/integridade"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error").exists());
    }

    // ------------------------------------------------------------------ RF08

    @Test
    void statusDosTresNos() throws Exception {
        when(client.getStatus(N1)).thenReturn(Optional.empty());
        when(client.getStatus(N2)).thenReturn(Optional.of(new NodeStatus("blockchain2", "REPLICA", 4L, "h4", true)));
        when(client.getStatus(N3)).thenReturn(Optional.of(new NodeStatus("blockchain3", "REPLICA", 3L, "h3", true)));

        mvc.perform(get("/api/nos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.servidor").value("WEB-02"))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.disponiveis").value(2))
                .andExpect(jsonPath("$.nos[0].no").value("blockchain1"))
                .andExpect(jsonPath("$.nos[0].url").value(N1))
                .andExpect(jsonPath("$.nos[0].disponivel").value(false))
                .andExpect(jsonPath("$.nos[0].coordenador").value(true))
                .andExpect(jsonPath("$.nos[1].disponivel").value(true))
                .andExpect(jsonPath("$.nos[1].coordenador").value(false))
                .andExpect(jsonPath("$.nos[1].papel").value("REPLICA"))
                .andExpect(jsonPath("$.nos[1].altura").value(4))
                .andExpect(jsonPath("$.nos[2].altura").value(3));
    }
}
