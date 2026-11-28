package br.edu.ifce.sd.blockchain.client;

import br.edu.ifce.sd.blockchain.config.NodeProperties;
import br.edu.ifce.sd.blockchain.model.Block;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** {@link PeerClient} via HTTP com timeouts curtos ({@code node.http-timeout-ms}). */
@Component
public class HttpPeerClient implements PeerClient {

    private static final Logger log = LoggerFactory.getLogger(HttpPeerClient.class);
    private static final ParameterizedTypeReference<List<Block>> CHAIN_TYPE = new ParameterizedTypeReference<>() {
    };

    private final RestClient restClient;

    public HttpPeerClient(RestClient.Builder builder, NodeProperties properties) {
        Duration timeout = Duration.ofMillis(properties.httpTimeoutMs());
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(timeout)
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(timeout);
        this.restClient = builder.requestFactory(requestFactory).build();
    }

    @Override
    public Optional<ReplicationAck> replicate(String peerUrl, Block block) {
        try {
            ReplicationAck ack = restClient.post()
                    .uri(peerUrl + "/api/replicate")
                    .body(block)
                    .retrieve()
                    .body(ReplicationAck.class);
            return Optional.ofNullable(ack);
        } catch (RestClientException e) {
            log.warn("Réplica {} não confirmou o bloco {}: {}", peerUrl, block.index(), e.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public List<Block> fetchChain(String nodeUrl) {
        try {
            List<Block> chain = restClient.get()
                    .uri(nodeUrl + "/api/chain")
                    .retrieve()
                    .body(CHAIN_TYPE);
            return chain == null ? List.of() : chain;
        } catch (RestClientException e) {
            throw new PeerUnavailableException("Falha ao obter cadeia de " + nodeUrl, e);
        }
    }
}
