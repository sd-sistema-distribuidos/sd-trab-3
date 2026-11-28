package br.edu.ifce.sd.web.cluster;

import br.edu.ifce.sd.web.blockchain.Block;
import br.edu.ifce.sd.web.blockchain.BlockchainClient;
import br.edu.ifce.sd.web.blockchain.BlockchainUnavailableException;
import br.edu.ifce.sd.web.blockchain.ChainSnapshot;
import br.edu.ifce.sd.web.blockchain.NodeStatus;
import br.edu.ifce.sd.web.blockchain.ValidationResult;
import java.net.URI;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;
import org.springframework.stereotype.Service;

/** Visualização da cadeia, integridade e monitoramento dos nós (RF05, RF06, RF08). */
@Service
public class ClusterService {

    private final BlockchainClient client;

    public ClusterService(BlockchainClient client) {
        this.client = client;
    }

    /** RF05: cadeia do primeiro nó disponível. */
    public BlockchainView blockchain() {
        ChainSnapshot snap = client.getChain();
        List<Block> blocos = snap.blocks();
        long altura = blocos.isEmpty() ? 0 : blocos.getLast().index();
        return new BlockchainView(snap.nodeUrl(), altura, blocos);
    }

    /** RF06: cada nó valida a própria cadeia; nenhum nó disponível bloqueia a consulta. */
    public IntegridadeView integridade() {
        List<IntegridadeNo> nos = queryAll(client::validate).stream()
                .map(r -> r.value()
                        .map(v -> new IntegridadeNo(nameOf(r.node()), r.node(), true,
                                v.valid(), v.invalidBlockIndex(), v.reason()))
                        .orElseGet(() -> new IntegridadeNo(nameOf(r.node()), r.node(), false, null, null, null)))
                .toList();
        List<IntegridadeNo> disponiveis = nos.stream().filter(IntegridadeNo::disponivel).toList();
        if (disponiveis.isEmpty()) {
            throw new BlockchainUnavailableException("Nenhum nó da blockchain disponível para verificar a integridade");
        }
        boolean valida = disponiveis.stream().allMatch(n -> Boolean.TRUE.equals(n.valida()));
        return new IntegridadeView(valida, disponiveis.size(), nos);
    }

    /** RF08: situação de todos os nós, disponíveis ou não. */
    public NosView nos() {
        List<NoStatus> nos = queryAll(client::getStatus).stream()
                .map(r -> toNoStatus(r.node(), r.value()))
                .toList();
        int disponiveis = (int) nos.stream().filter(NoStatus::disponivel).count();
        return new NosView(nos.size(), disponiveis, nos);
    }

    private NoStatus toNoStatus(String node, Optional<NodeStatus> status) {
        boolean coordenador = node.equals(client.getCoordinatorUrl());
        return status
                .map(s -> new NoStatus(s.nodeId() != null ? s.nodeId() : nameOf(node), node, true, coordenador,
                        s.role(), s.height(), s.lastHash(), s.valid()))
                .orElseGet(() -> new NoStatus(nameOf(node), node, false, coordenador, null, null, null, null));
    }

    private record NodeResult<T>(String node, Optional<T> value) {
    }

    /** Consulta todos os nós em paralelo, preservando a ordem (coordenador primeiro). */
    private <T> List<NodeResult<T>> queryAll(Function<String, Optional<T>> query) {
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<CompletableFuture<NodeResult<T>>> futures = client.getNodes().stream()
                    .map(node -> CompletableFuture.supplyAsync(() -> new NodeResult<>(node, query.apply(node)), executor)
                            .exceptionally(e -> new NodeResult<>(node, Optional.empty())))
                    .toList();
            return futures.stream().map(CompletableFuture::join).toList();
        }
    }

    /** Nome do nó a partir da URL (ex.: {@code http://blockchain2:8081} → {@code blockchain2}). */
    static String nameOf(String url) {
        try {
            String host = URI.create(url).getHost();
            return host != null ? host : url;
        } catch (IllegalArgumentException e) {
            return url;
        }
    }
}
