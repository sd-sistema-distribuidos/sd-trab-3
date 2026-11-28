package br.edu.ifce.sd.blockchain.service;

import static br.edu.ifce.sd.blockchain.support.TestChains.props;
import static br.edu.ifce.sd.blockchain.support.TestChains.repository;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.edu.ifce.sd.blockchain.config.NodeProperties;
import br.edu.ifce.sd.blockchain.config.NodeRole;
import br.edu.ifce.sd.blockchain.model.Block;
import br.edu.ifce.sd.blockchain.model.BlockData;
import br.edu.ifce.sd.blockchain.model.GenesisBlock;
import br.edu.ifce.sd.blockchain.repository.ChainRepository;
import br.edu.ifce.sd.blockchain.support.FakePeerClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BlockWriteServiceTest {

    private static final String R2 = "http://r2";
    private static final String R3 = "http://r3";
    private static final BlockData DATA = BlockData.cadastro("IMV-1", "Rua A", "Maria");

    @TempDir
    Path dir;

    private final HashService hashService = new HashService();
    private final ChainValidator validator = new ChainValidator(hashService);
    private final FakePeerClient peers = new FakePeerClient();

    private ChainRepository repo;

    private BlockWriteService service(NodeRole role) {
        NodeProperties p = props("blockchain1", role, dir, R2, R3);
        repo = repository(p);
        return new BlockWriteService(repo, validator, hashService, peers, p);
    }

    @Test
    void todasAsReplicasConfirmam() {
        peers.acking(R2).acking(R3);
        WriteResult r = service(NodeRole.COORDINATOR).write(DATA);

        assertThat(r.confirmations()).isEqualTo(3);
        assertThat(r.confirmedBy()).containsExactlyInAnyOrder(R2, R3);
        assertThat(r.block().index()).isEqualTo(1);
        assertThat(r.block().previousHash()).isEqualTo(GenesisBlock.get().hash());
        assertThat(repo.findAll()).containsExactly(GenesisBlock.get(), r.block());
        assertThat(validator.validate(repo.findAll()).valid()).isTrue();
    }

    @Test
    void umaReplicaBastaParaConfirmar() {
        peers.acking(R2).down(R3);
        WriteResult r = service(NodeRole.COORDINATOR).write(DATA);

        assertThat(r.confirmations()).isEqualTo(2);
        assertThat(r.confirmedBy()).containsExactly(R2);
        assertThat(repo.findAll()).hasSize(2);
    }

    @Test
    void semConfirmacaoBlocoEhDescartado() {
        peers.down(R2).throwing(R3);
        BlockWriteService service = service(NodeRole.COORDINATOR);

        assertThatThrownBy(() -> service.write(DATA)).isInstanceOf(WriteBlockedException.class);
        assertThat(repo.findAll()).containsExactly(GenesisBlock.get());
        assertThat(peers.replicateCalls).containsExactlyInAnyOrder(R2, R3);
    }

    @Test
    void replicaNaoAceitaEscrita() {
        BlockWriteService service = service(NodeRole.REPLICA);

        assertThatThrownBy(() -> service.write(DATA)).isInstanceOf(RoleNotAllowedException.class);
        assertThat(peers.replicateCalls).isEmpty();
    }

    @Test
    void cadeiaLocalAdulteradaBloqueiaEscrita() throws Exception {
        peers.acking(R2).acking(R3);
        BlockWriteService service = service(NodeRole.COORDINATOR);
        service.write(DATA);
        Path file = repo.getChainFile();
        Files.writeString(file, Files.readString(file).replace("\"Maria\"", "\"Fraudador\""));

        assertThatThrownBy(() -> service.write(DATA))
                .isInstanceOf(WriteBlockedException.class)
                .hasMessageContaining("inválida");
        assertThat(peers.replicateCalls).hasSize(2);
    }

    @Test
    void escritasConcorrentesSaoSequenciais() throws Exception {
        peers.acking(R2).acking(R3);
        BlockWriteService service = service(NodeRole.COORDINATOR);

        try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
            List<Future<WriteResult>> futures = IntStream.range(0, 20)
                    .mapToObj(i -> pool.submit(() -> service.write(BlockData.cadastro("IMV-" + i, "Rua", "Dono"))))
                    .toList();
            for (Future<WriteResult> f : futures) {
                f.get();
            }
        }

        List<Block> chain = repo.findAll();
        assertThat(chain).hasSize(21);
        assertThat(validator.validate(chain).valid()).isTrue();
    }
}
