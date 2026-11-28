package br.edu.ifce.sd.web.blockchain;

import java.util.List;

/**
 * Cadeia obtida em uma leitura.
 *
 * @param nodeUrl nó que respondeu (o coordenador ou, em failover, uma réplica).
 */
public record ChainSnapshot(String nodeUrl, List<Block> blocks) {

    public ChainSnapshot {
        blocks = blocks == null ? List.of() : List.copyOf(blocks);
    }
}
