package br.edu.ifce.sd.blockchain.support;

import br.edu.ifce.sd.blockchain.config.NodeProperties;
import br.edu.ifce.sd.blockchain.config.NodeRole;
import br.edu.ifce.sd.blockchain.model.Block;
import br.edu.ifce.sd.blockchain.model.BlockData;
import br.edu.ifce.sd.blockchain.model.GenesisBlock;
import br.edu.ifce.sd.blockchain.repository.ChainRepository;
import br.edu.ifce.sd.blockchain.service.HashService;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

public final class TestChains {

    public static final String COORDINATOR = "http://coord";
    private static final HashService HASH = new HashService();

    private TestChains() {
    }

    public static NodeProperties props(String id, NodeRole role, Path dataDir, String... peers) {
        return new NodeProperties(id, role, COORDINATOR, List.of(peers), dataDir.toString(), 200, 10_000);
    }

    public static ChainRepository repository(NodeProperties props) {
        ChainRepository repo = new ChainRepository(props, Jackson2ObjectMapperBuilder.json().build());
        repo.initialize();
        return repo;
    }

    public static Block next(Block previous, String imovelId) {
        return HASH.seal(previous.index() + 1, Instant.parse("2026-05-01T10:00:00Z").plusSeconds(previous.index()),
                BlockData.cadastro(imovelId, "Rua " + imovelId, "Dono " + imovelId), previous.hash());
    }

    /** Gênese + {@code n} blocos válidos. */
    public static List<Block> chain(int n) {
        List<Block> chain = new ArrayList<>(List.of(GenesisBlock.get()));
        for (int i = 1; i <= n; i++) {
            chain.add(next(chain.getLast(), "IMV-" + i));
        }
        return chain;
    }
}
