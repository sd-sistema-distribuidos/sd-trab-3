package br.edu.ifce.sd.web.imovel;

import br.edu.ifce.sd.web.blockchain.Block;
import br.edu.ifce.sd.web.blockchain.BlockData;
import br.edu.ifce.sd.web.blockchain.Operacao;
import java.time.Instant;

/** Fábrica de blocos para os testes. */
final class Chains {

    static final Block GENESIS = new Block(0, Instant.parse("2026-01-01T00:00:00Z"), null, "0", "g");

    private Chains() {
    }

    static Block cadastro(long index, String id, String endereco, String dono) {
        return block(index, new BlockData(Operacao.CADASTRO, id, endereco, dono, null));
    }

    static Block transferencia(long index, String id, String endereco, String novo, String anterior) {
        return block(index, new BlockData(Operacao.TRANSFERENCIA, id, endereco, novo, anterior));
    }

    static Block block(long index, BlockData data) {
        return new Block(index, Instant.parse("2026-05-01T10:00:00Z").plusSeconds(index), data, "p" + index, "h" + index);
    }
}
