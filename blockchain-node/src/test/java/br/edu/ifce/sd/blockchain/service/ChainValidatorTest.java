package br.edu.ifce.sd.blockchain.service;

import static org.assertj.core.api.Assertions.assertThat;

import br.edu.ifce.sd.blockchain.model.Block;
import br.edu.ifce.sd.blockchain.model.BlockData;
import br.edu.ifce.sd.blockchain.model.GenesisBlock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ChainValidatorTest {

    private final HashService hashService = new HashService();
    private final ChainValidator validator = new ChainValidator(hashService);

    /** Gênese + {@code n} blocos válidos. */
    private List<Block> validChain(int n) {
        List<Block> chain = new ArrayList<>(List.of(GenesisBlock.get()));
        for (int i = 1; i <= n; i++) {
            Block prev = chain.getLast();
            chain.add(hashService.seal(i, Instant.parse("2026-05-01T10:00:00Z").plusSeconds(i),
                    BlockData.cadastro("IMV-" + i, "Rua " + i, "Dono " + i), prev.hash()));
        }
        return chain;
    }

    @Test
    void cadeiaIntegraEhValida() {
        assertThat(validator.validate(validChain(3))).isEqualTo(ValidationResult.ok());
    }

    @Test
    void cadeiaSoComGeneseEhValida() {
        assertThat(validator.validate(List.of(GenesisBlock.get())).valid()).isTrue();
    }

    @Test
    void cadeiaVaziaEhInvalida() {
        ValidationResult r = validator.validate(List.of());
        assertThat(r.valid()).isFalse();
        assertThat(r.invalidBlockIndex()).isNull();
    }

    @Test
    void blocoAdulteradoSemRecalcularHash() {
        List<Block> chain = validChain(3);
        Block b2 = chain.get(2);
        chain.set(2, new Block(b2.index(), b2.timestamp(),
                BlockData.cadastro("IMV-2", "Rua 2", "Fraudador"), b2.previousHash(), b2.hash()));

        ValidationResult r = validator.validate(chain);
        assertThat(r.valid()).isFalse();
        assertThat(r.invalidBlockIndex()).isEqualTo(2L);
        assertThat(r.reason()).contains("Hash");
    }

    @Test
    void blocoAdulteradoComHashRecalculadoQuebraOProximo() {
        List<Block> chain = validChain(3);
        Block b1 = chain.get(1);
        chain.set(1, hashService.seal(b1.index(), b1.timestamp(),
                BlockData.cadastro("IMV-1", "Rua 1", "Fraudador"), b1.previousHash()));

        ValidationResult r = validator.validate(chain);
        assertThat(r.valid()).isFalse();
        assertThat(r.invalidBlockIndex()).isEqualTo(2L);
        assertThat(r.reason()).contains("previousHash");
    }

    @Test
    void sequenciaQuebradaPorIndiceErrado() {
        List<Block> chain = validChain(3);
        Block b2 = chain.get(2);
        chain.set(2, hashService.seal(5, b2.timestamp(), b2.data(), b2.previousHash()));

        ValidationResult r = validator.validate(chain);
        assertThat(r.valid()).isFalse();
        assertThat(r.invalidBlockIndex()).isEqualTo(2L);
        assertThat(r.reason()).contains("Índice");
    }

    @Test
    void sequenciaQuebradaPorBlocoRemovido() {
        List<Block> chain = validChain(3);
        chain.remove(1);

        ValidationResult r = validator.validate(chain);
        assertThat(r.valid()).isFalse();
        assertThat(r.invalidBlockIndex()).isEqualTo(1L);
    }

    @Test
    void geneseDiferenteEhInvalido() {
        List<Block> chain = validChain(1);
        chain.set(0, hashService.seal(0, Instant.parse("2020-01-01T00:00:00Z"), null, "0".repeat(64)));

        ValidationResult r = validator.validate(chain);
        assertThat(r.valid()).isFalse();
        assertThat(r.invalidBlockIndex()).isZero();
        assertThat(r.reason()).contains("gênese");
    }
}
