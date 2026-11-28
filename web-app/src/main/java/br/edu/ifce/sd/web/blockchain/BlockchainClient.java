package br.edu.ifce.sd.web.blockchain;

import br.edu.ifce.sd.web.config.WebProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Cliente REST da blockchain usado pela aplicação web (RD03).
 *
 * <ul>
 *   <li><b>Leituras</b>: tenta o coordenador e, em falha (timeout, conexão recusada, 5xx),
 *       as réplicas na ordem de {@code BLOCKCHAIN_NODES}; usa a primeira resposta.</li>
 *   <li><b>Escritas</b>: sempre no coordenador; 503 ou coordenador fora do ar viram
 *       {@link WriteBlockedException}.</li>
 * </ul>
 *
 * <p>Não guarda nada localmente (RD08): toda chamada vai aos nós.
 */
@Component
public class BlockchainClient {

    private static final Logger log = LoggerFactory.getLogger(BlockchainClient.class);
    private static final ParameterizedTypeReference<List<Block>> CHAIN_TYPE = new ParameterizedTypeReference<>() {
    };

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String coordinatorUrl;
    private final List<String> readOrder;

    public BlockchainClient(RestClient.Builder builder, ObjectMapper objectMapper, WebProperties properties) {
        Duration timeout = Duration.ofMillis(properties.httpTimeoutMs());
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(timeout)
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(timeout);
        this.restClient = builder.requestFactory(requestFactory).build();
        this.objectMapper = objectMapper;
        this.coordinatorUrl = stripSlash(properties.coordinatorUrl());

        Set<String> order = new LinkedHashSet<>();
        order.add(coordinatorUrl);
        properties.blockchainNodes().stream().map(BlockchainClient::stripSlash).forEach(order::add);
        this.readOrder = List.copyOf(order);
    }

    public String getCoordinatorUrl() {
        return coordinatorUrl;
    }

    /** Coordenador primeiro, depois as réplicas. */
    public List<String> getNodes() {
        return readOrder;
    }

    /** Cadeia confirmada do primeiro nó disponível. */
    public ChainSnapshot getChain() {
        List<String> failures = new ArrayList<>();
        for (String node : readOrder) {
            try {
                List<Block> blocks = restClient.get().uri(node + "/api/chain").retrieve().body(CHAIN_TYPE);
                if (!node.equals(coordinatorUrl)) {
                    log.info("Leitura atendida por réplica {} (failover)", node);
                }
                return new ChainSnapshot(node, blocks);
            } catch (RestClientException e) {
                log.warn("Nó {} indisponível para leitura: {}", node, e.getMessage());
                failures.add(node);
            }
        }
        throw new BlockchainUnavailableException("Nenhum nó da blockchain disponível: " + failures);
    }

    /** Status de um nó específico; vazio se o nó não respondeu. */
    public Optional<NodeStatus> getStatus(String node) {
        return probe(node, "/api/status", NodeStatus.class);
    }

    /** Validação da cadeia feita por um nó específico; vazio se o nó não respondeu. */
    public Optional<ValidationResult> validate(String node) {
        return probe(node, "/api/chain/validate", ValidationResult.class);
    }

    private <T> Optional<T> probe(String node, String path, Class<T> type) {
        try {
            return Optional.ofNullable(restClient.get().uri(node + path).retrieve().body(type));
        } catch (RestClientException e) {
            log.warn("Nó {} indisponível ({}): {}", node, path, e.getMessage());
            return Optional.empty();
        }
    }

    /** Envia um novo bloco ao coordenador. */
    public WriteResult write(BlockData data) {
        try {
            return restClient.post().uri(coordinatorUrl + "/api/blocks").body(data).retrieve().body(WriteResult.class);
        } catch (HttpStatusCodeException e) {
            String message = errorMessage(e);
            if (e.getStatusCode().value() == 503) {
                throw new WriteBlockedException("Escrita bloqueada: " + message);
            }
            if (e.getStatusCode().is4xxClientError()) {
                throw new BlockchainRequestException(e.getStatusCode().value(), message);
            }
            throw new WriteBlockedException("Escrita bloqueada: coordenador respondeu "
                    + e.getStatusCode().value() + " (" + message + ")");
        } catch (RestClientException e) {
            log.warn("Coordenador {} indisponível para escrita: {}", coordinatorUrl, e.getMessage());
            throw new WriteBlockedException("Escrita bloqueada: coordenador indisponível");
        }
    }

    /** Extrai {@code error} do corpo JSON do nó, se houver. */
    private String errorMessage(HttpStatusCodeException e) {
        try {
            JsonNode body = objectMapper.readTree(e.getResponseBodyAsString());
            if (body != null && body.hasNonNull("error")) {
                return body.get("error").asText();
            }
        } catch (Exception ignored) {
            // corpo não é JSON
        }
        return e.getStatusText();
    }

    private static String stripSlash(String url) {
        return url != null && url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
