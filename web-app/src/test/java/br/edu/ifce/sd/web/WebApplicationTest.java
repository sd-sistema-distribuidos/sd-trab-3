package br.edu.ifce.sd.web;

import static org.assertj.core.api.Assertions.assertThat;

import br.edu.ifce.sd.web.blockchain.BlockchainClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "app.coordinator-url=http://blockchain1:8081",
        "app.blockchain-nodes=http://blockchain1:8081,http://blockchain2:8081,http://blockchain3:8081"
})
class WebApplicationTest {

    @Autowired
    BlockchainClient client;

    @Test
    void clienteConfiguradoComNosDoAmbiente() {
        assertThat(client.getCoordinatorUrl()).isEqualTo("http://blockchain1:8081");
        assertThat(client.getNodes()).containsExactly(
                "http://blockchain1:8081", "http://blockchain2:8081", "http://blockchain3:8081");
    }
}
