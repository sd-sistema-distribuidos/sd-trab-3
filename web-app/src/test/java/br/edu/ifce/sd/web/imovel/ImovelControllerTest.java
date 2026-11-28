package br.edu.ifce.sd.web.imovel;

import static br.edu.ifce.sd.web.imovel.Chains.GENESIS;
import static br.edu.ifce.sd.web.imovel.Chains.cadastro;
import static br.edu.ifce.sd.web.imovel.Chains.transferencia;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.edu.ifce.sd.web.api.ApiExceptionHandler;
import br.edu.ifce.sd.web.blockchain.Block;
import br.edu.ifce.sd.web.blockchain.BlockData;
import br.edu.ifce.sd.web.blockchain.BlockchainClient;
import br.edu.ifce.sd.web.blockchain.BlockchainUnavailableException;
import br.edu.ifce.sd.web.blockchain.ChainSnapshot;
import br.edu.ifce.sd.web.blockchain.Operacao;
import br.edu.ifce.sd.web.blockchain.WriteBlockedException;
import br.edu.ifce.sd.web.blockchain.WriteResult;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ImovelController.class)
@Import({ImovelService.class, ApiExceptionHandler.class})
class ImovelControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    BlockchainClient client;

    private final List<Block> chain = new ArrayList<>();

    @BeforeEach
    void setUp() {
        chain.clear();
        chain.add(GENESIS);
        chain.add(cadastro(1, "IMV-1", "Rua A", "Maria"));
        when(client.getChain()).thenAnswer(inv -> new ChainSnapshot("http://n1", chain));
        when(client.write(any())).thenAnswer(inv -> {
            BlockData d = inv.getArgument(0);
            Block b = Chains.block(chain.size(), d);
            return new WriteResult(b, 2, List.of("blockchain2"));
        });
    }

    // ------------------------------------------------------------------ RF01

    @Test
    void cadastroGeraBlocoCadastro() throws Exception {
        mvc.perform(post("/api/imoveis").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\" IMV-2 \",\"endereco\":\"Rua B\",\"proprietario\":\"João\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imovel.id").value("IMV-2"))
                .andExpect(jsonPath("$.imovel.proprietario").value("João"))
                .andExpect(jsonPath("$.imovel.cadastradoEm").value("2026-05-01T10:00:02Z"))
                .andExpect(jsonPath("$.bloco.index").value(2))
                .andExpect(jsonPath("$.confirmacoes").value(2));

        ArgumentCaptor<BlockData> sent = ArgumentCaptor.forClass(BlockData.class);
        verify(client).write(sent.capture());
        org.assertj.core.api.Assertions.assertThat(sent.getValue())
                .isEqualTo(new BlockData(Operacao.CADASTRO, "IMV-2", "Rua B", "João", null));
    }

    @Test
    void cadastroComCamposFaltandoEh400() throws Exception {
        mvc.perform(post("/api/imoveis").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"IMV-2\",\"endereco\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("endereco é obrigatório; proprietario é obrigatório"));
        verify(client, never()).write(any());
    }

    @Test
    void cadastroSemCorpoEh400() throws Exception {
        mvc.perform(post("/api/imoveis").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cadastroComIdDuplicadoEh409() throws Exception {
        mvc.perform(post("/api/imoveis").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"IMV-1\",\"endereco\":\"Rua X\",\"proprietario\":\"Ana\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Já existe imóvel cadastrado com o ID IMV-1"));
        verify(client, never()).write(any());
    }

    @Test
    void escritaBloqueadaEh503() throws Exception {
        when(client.write(any())).thenThrow(new WriteBlockedException("Escrita bloqueada: coordenador indisponível"));

        mvc.perform(post("/api/imoveis").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"IMV-2\",\"endereco\":\"Rua B\",\"proprietario\":\"João\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error").value("Escrita bloqueada: coordenador indisponível"));
    }

    // ------------------------------------------------------------------ RF02

    @Test
    void listagemComProprietarioAtual() throws Exception {
        chain.add(transferencia(2, "IMV-1", "Rua A", "Pedro", "Maria"));
        chain.add(cadastro(3, "IMV-2", "Rua B", "João"));

        mvc.perform(get("/api/imoveis"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imoveis.length()").value(2))
                .andExpect(jsonPath("$.imoveis[0].id").value("IMV-1"))
                .andExpect(jsonPath("$.imoveis[0].proprietario").value("Pedro"))
                .andExpect(jsonPath("$.imoveis[1].proprietario").value("João"));
    }

    @Test
    void nenhumNoDisponivelEh503() throws Exception {
        when(client.getChain()).thenThrow(new BlockchainUnavailableException("Nenhum nó da blockchain disponível"));

        mvc.perform(get("/api/imoveis")).andExpect(status().isServiceUnavailable());
    }

    // ------------------------------------------------------------------ RF03

    @Test
    void transferenciaGeraBlocoTransferencia() throws Exception {
        mvc.perform(post("/api/imoveis/IMV-1/transferencias").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"novoProprietario\":\"Pedro\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imovel.proprietario").value("Pedro"))
                .andExpect(jsonPath("$.imovel.cadastradoEm").value("2026-05-01T10:00:01Z"))
                .andExpect(jsonPath("$.bloco.data.operacao").value("TRANSFERENCIA"))
                .andExpect(jsonPath("$.bloco.data.proprietarioAnterior").value("Maria"));

        verify(client).write(new BlockData(Operacao.TRANSFERENCIA, "IMV-1", "Rua A", "Pedro", "Maria"));
    }

    @Test
    void transferenciaDeImovelInexistenteEh404() throws Exception {
        mvc.perform(post("/api/imoveis/NAO-EXISTE/transferencias").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"novoProprietario\":\"Pedro\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Imóvel não encontrado: NAO-EXISTE"));
        verify(client, never()).write(any());
    }

    @Test
    void transferenciaParaOProprioDonoEh409() throws Exception {
        mvc.perform(post("/api/imoveis/IMV-1/transferencias").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"novoProprietario\":\" maria \"}"))
                .andExpect(status().isConflict());
        verify(client, never()).write(any());
    }

    @Test
    void transferenciaSemNovoProprietarioEh400() throws Exception {
        mvc.perform(post("/api/imoveis/IMV-1/transferencias").contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("novoProprietario é obrigatório"));
    }

    // ------------------------------------------------------------------ RF04

    @Test
    void historicoEmOrdemCronologica() throws Exception {
        chain.add(cadastro(2, "IMV-2", "Rua B", "João"));
        chain.add(transferencia(3, "IMV-1", "Rua A", "Pedro", "Maria"));

        mvc.perform(get("/api/imoveis/IMV-1/historico"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imovelId").value("IMV-1"))
                .andExpect(jsonPath("$.proprietarioAtual").value("Pedro"))
                .andExpect(jsonPath("$.registros.length()").value(2))
                .andExpect(jsonPath("$.registros[0].operacao").value("CADASTRO"))
                .andExpect(jsonPath("$.registros[0].proprietario").value("Maria"))
                .andExpect(jsonPath("$.registros[0].proprietarioAnterior").doesNotExist())
                .andExpect(jsonPath("$.registros[1].bloco").value(3))
                .andExpect(jsonPath("$.registros[1].proprietarioAnterior").value("Maria"))
                .andExpect(jsonPath("$.registros[1].hash").value("h3"));
    }

    @Test
    void historicoDeImovelInexistenteEh404() throws Exception {
        mvc.perform(get("/api/imoveis/NAO-EXISTE/historico")).andExpect(status().isNotFound());
    }
}
