package br.edu.ifce.sd.blockchain.support;

import br.edu.ifce.sd.blockchain.client.PeerClient;
import br.edu.ifce.sd.blockchain.client.PeerUnavailableException;
import br.edu.ifce.sd.blockchain.client.ReplicationAck;
import br.edu.ifce.sd.blockchain.model.Block;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiFunction;
import java.util.function.Function;

/** PeerClient em memória para testes: comportamento de cada peer configurável. */
public class FakePeerClient implements PeerClient {

    private final Map<String, BiFunction<String, Block, Optional<ReplicationAck>>> replicateBehavior = new ConcurrentHashMap<>();
    private final Map<String, Function<String, List<Block>>> chainBehavior = new ConcurrentHashMap<>();
    public final List<String> replicateCalls = new CopyOnWriteArrayList<>();
    public final List<String> fetchCalls = new CopyOnWriteArrayList<>();

    public FakePeerClient acking(String peer) {
        replicateBehavior.put(peer, (url, b) -> Optional.of(new ReplicationAck(url, b.index(), ReplicationAck.APPENDED)));
        return this;
    }

    public FakePeerClient down(String peer) {
        replicateBehavior.put(peer, (url, b) -> Optional.empty());
        chainBehavior.put(peer, url -> {
            throw new PeerUnavailableException(url + " fora do ar", null);
        });
        return this;
    }

    public FakePeerClient throwing(String peer) {
        replicateBehavior.put(peer, (url, b) -> {
            throw new IllegalStateException("erro inesperado");
        });
        return this;
    }

    public FakePeerClient serving(String node, List<Block> chain) {
        chainBehavior.put(node, url -> chain);
        return this;
    }

    @Override
    public Optional<ReplicationAck> replicate(String peerUrl, Block block) {
        replicateCalls.add(peerUrl);
        return replicateBehavior.getOrDefault(peerUrl, (u, b) -> Optional.empty()).apply(peerUrl, block);
    }

    @Override
    public List<Block> fetchChain(String nodeUrl) {
        fetchCalls.add(nodeUrl);
        Function<String, List<Block>> f = chainBehavior.get(nodeUrl);
        if (f == null) {
            throw new PeerUnavailableException(nodeUrl + " desconhecido", null);
        }
        return f.apply(nodeUrl);
    }
}
