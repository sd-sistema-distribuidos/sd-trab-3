package br.edu.ifce.sd.blockchain.model;

import br.edu.ifce.sd.blockchain.service.HashService;
import java.time.Instant;

/**
 * Bloco gênese fixo: todos os campos são constantes, de modo que todos os nós
 * produzem exatamente o mesmo bloco (e o mesmo hash) de forma independente.
 * O gênese não carrega dados de negócio ({@code data == null}).
 */
public final class GenesisBlock {

    public static final long INDEX = 0;
    public static final Instant TIMESTAMP = Instant.parse("2026-01-01T00:00:00Z");
    public static final String PREVIOUS_HASH = "0".repeat(64);

    private static final Block BLOCK = new HashService().seal(INDEX, TIMESTAMP, null, PREVIOUS_HASH);

    private GenesisBlock() {
    }

    public static Block get() {
        return BLOCK;
    }

    public static boolean isGenesis(Block block) {
        return BLOCK.equals(block);
    }
}
