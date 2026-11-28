package br.edu.ifce.sd.blockchain.service;

import br.edu.ifce.sd.blockchain.client.PeerClient;
import br.edu.ifce.sd.blockchain.client.ReplicationAck;
import br.edu.ifce.sd.blockchain.config.NodeProperties;
import br.edu.ifce.sd.blockchain.model.Block;
import br.edu.ifce.sd.blockchain.model.BlockData;
import br.edu.ifce.sd.blockchain.repository.ChainRepository;
import jakarta.annotation.PreDestroy;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Escrita de blocos no coordenador (RD04/RD05).
 *
 * <p>As escritas são serializadas por um lock justo (fila única, ordem de chegada).
 * Para cada escrita: cria o bloco candidato sobre o último bloco em disco, envia-o
 * a todas as réplicas em paralelo e só o grava localmente se ao menos uma réplica
 * confirmar. Sem confirmação o candidato é descartado e a escrita é bloqueada (503);
 * como ele nunca foi gravado no coordenador, não aparece em {@code GET /api/chain}.
 */
@Service
public class BlockWriteService {

    private static final Logger log = LoggerFactory.getLogger(BlockWriteService.class);
    static final int MIN_REPLICA_CONFIRMATIONS = 1;

    private final ChainRepository repository;
    private final ChainValidator validator;
    private final HashService hashService;
    private final PeerClient peerClient;
    private final NodeProperties properties;
    private final ReentrantLock writeLock = new ReentrantLock(true);
    private final ExecutorService replicationExecutor = Executors.newVirtualThreadPerTaskExecutor();

    public BlockWriteService(ChainRepository repository, ChainValidator validator, HashService hashService,
                             PeerClient peerClient, NodeProperties properties) {
        this.repository = repository;
        this.validator = validator;
        this.hashService = hashService;
        this.peerClient = peerClient;
        this.properties = properties;
    }

    public WriteResult write(BlockData data) {
        if (!properties.isCoordinator()) {
            throw new RoleNotAllowedException("Escrita permitida apenas no coordenador (" + properties.coordinatorUrl() + ")");
        }
        writeLock.lock();
        try {
            List<Block> chain = repository.findAll();
            ValidationResult validation = validator.validate(chain);
            if (!validation.valid()) {
                throw new WriteBlockedException("Cadeia local do coordenador inválida: " + validation.reason());
            }
            Block last = chain.getLast();
            Block candidate = hashService.seal(last.index() + 1,
                    Instant.now().truncatedTo(ChronoUnit.MILLIS), data, last.hash());

            List<String> confirmedBy = replicateToPeers(candidate);
            if (confirmedBy.size() < MIN_REPLICA_CONFIRMATIONS) {
                log.warn("Bloco {} descartado: nenhuma réplica confirmou", candidate.index());
                throw new WriteBlockedException("Escrita bloqueada: nenhuma réplica confirmou o bloco");
            }
            repository.append(candidate);
            log.info("Bloco {} confirmado por coordenador + {}", candidate.index(), confirmedBy);
            return new WriteResult(candidate, confirmedBy.size() + 1, confirmedBy);
        } finally {
            writeLock.unlock();
        }
    }

    private List<String> replicateToPeers(Block candidate) {
        long maxWaitMs = 2L * properties.httpTimeoutMs() + 500;
        List<CompletableFuture<Optional<ReplicationAck>>> futures = properties.peers().stream()
                .map(peer -> CompletableFuture
                        .supplyAsync(() -> peerClient.replicate(peer, candidate), replicationExecutor)
                        .completeOnTimeout(Optional.empty(), maxWaitMs, TimeUnit.MILLISECONDS)
                        .exceptionally(e -> Optional.empty()))
                .toList();
        return futures.stream()
                .map(CompletableFuture::join)
                .flatMap(Optional::stream)
                .map(ReplicationAck::nodeId)
                .toList();
    }

    @PreDestroy
    void shutdown() {
        replicationExecutor.shutdownNow();
    }
}
