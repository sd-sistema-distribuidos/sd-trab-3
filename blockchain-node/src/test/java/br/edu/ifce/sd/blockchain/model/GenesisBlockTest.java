package br.edu.ifce.sd.blockchain.model;

import static org.assertj.core.api.Assertions.assertThat;

import br.edu.ifce.sd.blockchain.service.HashService;
import org.junit.jupiter.api.Test;

class GenesisBlockTest {

    private final HashService hashService = new HashService();

    @Test
    void geneseTemCamposFixos() {
        Block genesis = GenesisBlock.get();

        assertThat(genesis.index()).isZero();
        assertThat(genesis.timestamp()).isEqualTo(GenesisBlock.TIMESTAMP);
        assertThat(genesis.data()).isNull();
        assertThat(genesis.previousHash()).isEqualTo("0".repeat(64));
        assertThat(hashService.hasValidHash(genesis)).isTrue();
    }

    @Test
    void geneseEhIdenticoQuandoRecriado() {
        Block recriado = new HashService().seal(
                GenesisBlock.INDEX, GenesisBlock.TIMESTAMP, null, GenesisBlock.PREVIOUS_HASH);

        assertThat(recriado).isEqualTo(GenesisBlock.get());
        assertThat(GenesisBlock.isGenesis(recriado)).isTrue();
    }
}
