package br.edu.ifce.sd.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import br.edu.ifce.sd.web.blockchain.BlockchainClient;
import br.edu.ifce.sd.web.blockchain.ChainSnapshot;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** RF07 de ponta a ponta, com o servidor embutido (inclui respostas de erro do Spring e o actuator). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "app.server-name=WEB-01")
class ServerNameTest {

    @Autowired
    TestRestTemplate http;

    @MockitoBean
    BlockchainClient client;

    @Test
    void respostaDeSucessoTemHeaderECampo() {
        Mockito.when(client.getChain()).thenReturn(new ChainSnapshot("http://n1", List.of()));

        ResponseEntity<String> r = http.getForEntity("/api/imoveis", String.class);

        assertThat(r.getHeaders().getFirst("X-Server-Name")).isEqualTo("WEB-01");
        assertThat(r.getBody()).startsWith("{\"servidor\":\"WEB-01\",\"imoveis\":[]");
    }

    @Test
    void rotaInexistenteTambemIdentificaOServidor() {
        ResponseEntity<String> r = http.getForEntity("/api/nao-existe", String.class);

        assertThat(r.getStatusCode().value()).isEqualTo(404);
        assertThat(r.getHeaders().getFirst("X-Server-Name")).isEqualTo("WEB-01");
    }

    @Test
    void healthCheckTemHeaderMasCorpoIntacto() {
        ResponseEntity<String> r = http.getForEntity("/actuator/health", String.class);

        assertThat(r.getHeaders().getFirst("X-Server-Name")).isEqualTo("WEB-01");
        assertThat(r.getBody()).doesNotContain("servidor");
    }
}
