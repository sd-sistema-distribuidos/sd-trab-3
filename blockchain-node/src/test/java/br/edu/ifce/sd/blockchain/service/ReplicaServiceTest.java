package br.edu.ifce.sd.blockchain.service;

import static br.edu.ifce.sd.blockchain.support.TestChains.COORDINATOR;
import static br.edu.ifce.sd.blockchain.support.TestChains.chain;
import static br.edu.ifce.sd.blockchain.support.TestChains.next;
import static br.edu.ifce.sd.blockchain.support.TestChains.props;
import static br.edu.ifce.sd.blockchain.support.TestChains.repository;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.edu.ifce.sd.blockchain.client.ReplicationAck;
import br.edu.ifce.sd.blockchain.config.NodeProperties;
import br.edu.ifce.sd.blockchain.config.NodeRole;
import br.edu.ifce.sd.blockchain.model.Block;
import br.edu.ifce.sd.blockchain.model.BlockData;
import br.edu.ifce.sd.blockchain.model.GenesisBlock;
import br.edu.ifce.sd.blockchain.repository.ChainRepository;
import br.edu.ifce.sd.blockchain.support.FakePeerClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReplicaServiceTest {

    @TempDir
    Path dir;

    private final HashService hashService = new HashService();
    private final ChainValidator validator = new ChainValidator(hashService);
    private final FakePeerClient peers = new FakePeerClient();

    private ChainRepository repo;

    private ReplicaService service(NodeRole role) {
        NodeProperties p = props("blockchain2", role, dir, COORDINATOR);
        repo = repository(p);
        return new ReplicaService(repo, validator, hashService, peers, p);
    }

    @Test
    void aceitaProximoBloco() {
        ReplicaService service = service(NodeRole.REPLICA);
        Block b1 = next(GenesisBlock.get(), "IMV-1");

        ReplicationAck ack = service.receive(b1);

        assertThat(ack).isEqualTo(new ReplicationAck("blockchain2", 1, ReplicationAck.APPENDED));
        assertThat(repo.findAll()).containsExactly(GenesisBlock.get(), b1);
        assertThat(peers.fetchCalls).isEmpty();
    }

    @Test
    void blocoRepetidoEhIdempotente() {
        ReplicaService service = service(NodeRole.REPLICA);
        Block b1 = next(GenesisBlock.get(), "IMV-1");
        service.receive(b1);

        assertThat(service.receive(b1).status()).isEqualTo(ReplicationAck.ALREADY_PRESENT);
        assertThat(repo.findAll()).hasSize(2);
    }

    @Test
    void rejeitaHashInvalidoSemSincronizar() {
        ReplicaService service = service(NodeRole.REPLICA);
        Block b1 = next(GenesisBlock.get(), "IMV-1");
        Block adulterado = new Block(1, b1.timestamp(), BlockData.cadastro("IMV-1", "Rua", "Fraudador"),
                b1.previousHash(), b1.hash());

        assertThatThrownBy(() -> service.receive(adulterado)).isInstanceOf(InvalidBlockException.class);
        assertThat(repo.findAll()).containsExactly(GenesisBlock.get());
        assertThat(peers.fetchCalls).isEmpty();
    }

    @Test
    void rejeitaPreviousHashErradoQuandoCoordenadorNaoConfirma() {
        ReplicaService service = service(NodeRole.REPLICA);
        peers.serving(COORDINATOR, List.of(GenesisBlock.get()));
        Block orfao = hashService.seal(1, GenesisBlock.TIMESTAMP, BlockData.cadastro("X", "Rua", "Y"), "f".repeat(64));

        assertThatThrownBy(() -> service.receive(orfao)).isInstanceOf(InvalidBlockException.class);
        assertThat(repo.findAll()).containsExactly(GenesisBlock.get());
    }

    @Test
    void replicaAtrasadaSincronizaEAceita() {
        ReplicaService service = service(NodeRole.REPLICA);
        List<Block> coordChain = chain(3);
        peers.serving(COORDINATOR, coordChain);
        Block b4 = next(coordChain.getLast(), "IMV-4");

        ReplicationAck ack = service.receive(b4);

        assertThat(ack.status()).isEqualTo(ReplicationAck.APPENDED);
        assertThat(peers.fetchCalls).containsExactly(COORDINATOR);
        List<Block> expected = new ArrayList<>(coordChain);
        expected.add(b4);
        assertThat(repo.findAll()).isEqualTo(expected);
    }

    @Test
    void replicaAtrasadaComCoordenadorInacessivelRejeita() {
        ReplicaService service = service(NodeRole.REPLICA);
        peers.down(COORDINATOR);
        Block b4 = next(chain(3).getLast(), "IMV-4");

        assertThatThrownBy(() -> service.receive(b4)).isInstanceOf(InvalidBlockException.class);
        assertThat(repo.findAll()).containsExactly(GenesisBlock.get());
    }

    @Test
    void blocoFantasmaDivergenteEhDescartadoNaSincronizacao() {
        // a réplica gravou um bloco 1 que o coordenador acabou descartando (sem maioria)
        ReplicaService service = service(NodeRole.REPLICA);
        Block fantasma = next(GenesisBlock.get(), "FANTASMA");
        repo.append(fantasma);
        peers.serving(COORDINATOR, List.of(GenesisBlock.get()));
        Block b1 = next(GenesisBlock.get(), "IMV-1");

        service.receive(b1);

        assertThat(repo.findAll()).containsExactly(GenesisBlock.get(), b1);
    }

    @Test
    void cadeiaLocalAdulteradaEhReparadaPelaSincronizacao() throws Exception {
        ReplicaService service = service(NodeRole.REPLICA);
        List<Block> coordChain = chain(1);
        repo.save(coordChain);
        Path file = repo.getChainFile();
        Files.writeString(file, Files.readString(file).replace("\"Dono IMV-1\"", "\"Fraudador\""));
        peers.serving(COORDINATOR, coordChain);
        Block b2 = next(coordChain.getLast(), "IMV-2");

        service.receive(b2);

        assertThat(repo.findAll()).containsExactly(coordChain.get(0), coordChain.get(1), b2);
    }

    @Test
    void coordenadorNaoRecebeReplicacao() {
        ReplicaService service = service(NodeRole.COORDINATOR);

        assertThatThrownBy(() -> service.receive(next(GenesisBlock.get(), "IMV-1")))
                .isInstanceOf(RoleNotAllowedException.class);
    }

    @Test
    void sincronizacaoIgnoraCadeiaRemotaInvalida() {
        ReplicaService service = service(NodeRole.REPLICA);
        List<Block> remota = new ArrayList<>(chain(2));
        Block b2 = remota.get(2);
        remota.set(2, new Block(2, b2.timestamp(), BlockData.cadastro("X", "Y", "Z"), b2.previousHash(), b2.hash()));
        peers.serving(COORDINATOR, remota);

        assertThat(service.syncFromCoordinator()).isEqualTo(ReplicaService.SyncResult.FAILED);
        assertThat(repo.findAll()).containsExactly(GenesisBlock.get());
    }

    @Test
    void sincronizacaoSemMudancas() {
        ReplicaService service = service(NodeRole.REPLICA);
        peers.serving(COORDINATOR, List.of(GenesisBlock.get()));

        assertThat(service.syncFromCoordinator()).isEqualTo(ReplicaService.SyncResult.UNCHANGED);
    }
}
