package br.edu.ifce.sd.blockchain.service;

import br.edu.ifce.sd.blockchain.client.PeerClient;
import br.edu.ifce.sd.blockchain.client.PeerUnavailableException;
import br.edu.ifce.sd.blockchain.client.ReplicationAck;
import br.edu.ifce.sd.blockchain.config.NodeProperties;
import br.edu.ifce.sd.blockchain.model.Block;
import br.edu.ifce.sd.blockchain.repository.ChainRepository;
import br.edu.ifce.sd.blockchain.repository.ChainStorageException;
import java.util.List;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Lado da réplica: recebimento de blocos do coordenador e sincronização da cadeia completa.
 *
 * <p>Os dois métodos públicos são {@code synchronized}, de modo que recebimento e
 * sincronização (inclusive a periódica da Task 08) nunca alteram a cadeia ao mesmo tempo.
 */
@Service
public class ReplicaService {

    private static final Logger log = LoggerFactory.getLogger(ReplicaService.class);

    public enum SyncResult { UPDATED, UNCHANGED, FAILED }

    private enum Outcome { APPENDED, ALREADY_PRESENT, NEEDS_SYNC }

    private final ChainRepository repository;
    private final ChainValidator validator;
    private final HashService hashService;
    private final PeerClient peerClient;
    private final NodeProperties properties;

    public ReplicaService(ChainRepository repository, ChainValidator validator, HashService hashService,
                          PeerClient peerClient, NodeProperties properties) {
        this.repository = repository;
        this.validator = validator;
        this.hashService = hashService;
        this.peerClient = peerClient;
        this.properties = properties;
    }

    /**
     * Recebe um bloco do coordenador. Aceita se for o próximo da cadeia local
     * ({@code index == altura + 1} e {@code previousHash} correto). Se a réplica estiver
     * atrasada, divergente ou com a cadeia local inválida, sincroniza com o coordenador
     * e tenta novamente uma vez.
     */
    public synchronized ReplicationAck receive(Block block) {
        if (properties.isCoordinator()) {
            throw new RoleNotAllowedException("O coordenador não recebe blocos replicados");
        }
        if (block == null || !hashService.hasValidHash(block)) {
            throw new InvalidBlockException("Hash do bloco não corresponde ao conteúdo");
        }
        Outcome outcome = tryAppend(block);
        if (outcome == Outcome.NEEDS_SYNC) {
            log.info("Bloco {} não encaixa na cadeia local; sincronizando com o coordenador", block.index());
            if (doSync() == SyncResult.FAILED) {
                throw new InvalidBlockException("Bloco " + block.index()
                        + " não encaixa na cadeia local e a sincronização com o coordenador falhou");
            }
            outcome = tryAppend(block);
        }
        return switch (outcome) {
            case APPENDED -> new ReplicationAck(properties.id(), block.index(), ReplicationAck.APPENDED);
            case ALREADY_PRESENT -> new ReplicationAck(properties.id(), block.index(), ReplicationAck.ALREADY_PRESENT);
            case NEEDS_SYNC -> throw new InvalidBlockException("Bloco " + block.index()
                    + " incompatível com a cadeia do coordenador");
        };
    }

    /**
     * Baixa a cadeia completa do coordenador e substitui a local se a recebida for
     * válida e diferente (RD06). Se o coordenador estiver indisponível ou enviar uma
     * cadeia inválida, a cópia local é mantida.
     *
     * <p>"Diferente" (e não apenas "maior") porque o coordenador é a autoridade: uma
     * réplica pode ter gravado um bloco que o coordenador acabou descartando por falta
     * de maioria, e essa cópia precisa ser corrigida mesmo sendo mais longa.
     */
    public synchronized SyncResult syncFromCoordinator() {
        return doSync();
    }

    private Outcome tryAppend(Block block) {
        List<Block> chain;
        try {
            chain = repository.findAll();
        } catch (ChainStorageException e) {
            return Outcome.NEEDS_SYNC;
        }
        if (!validator.validate(chain).valid()) {
            return Outcome.NEEDS_SYNC;
        }
        Block last = chain.getLast();
        long expected = last.index() + 1;
        if (block.index() == expected && Objects.equals(block.previousHash(), last.hash())) {
            repository.append(block);
            log.info("Bloco {} replicado", block.index());
            return Outcome.APPENDED;
        }
        if (block.index() >= 0 && block.index() <= last.index() && chain.get((int) block.index()).equals(block)) {
            return Outcome.ALREADY_PRESENT;
        }
        return Outcome.NEEDS_SYNC;
    }

    private SyncResult doSync() {
        if (properties.isCoordinator()) {
            return SyncResult.UNCHANGED;
        }
        List<Block> remote;
        try {
            remote = peerClient.fetchChain(properties.coordinatorUrl());
        } catch (PeerUnavailableException e) {
            log.warn("Sincronização falhou: {}", e.getMessage());
            return SyncResult.FAILED;
        }
        ValidationResult validation = validator.validate(remote);
        if (!validation.valid()) {
            log.warn("Cadeia recebida do coordenador é inválida ({}); mantendo cópia local", validation.reason());
            return SyncResult.FAILED;
        }
        List<Block> local;
        try {
            local = repository.findAll();
        } catch (ChainStorageException e) {
            local = List.of();
        }
        if (local.equals(remote)) {
            return SyncResult.UNCHANGED;
        }
        repository.save(remote);
        log.info("Cadeia sincronizada com o coordenador: {} -> {} blocos", local.size(), remote.size());
        return SyncResult.UPDATED;
    }
}
