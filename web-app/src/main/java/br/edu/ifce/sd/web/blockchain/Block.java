package br.edu.ifce.sd.web.blockchain;

import java.time.Instant;

/** Bloco confirmado, como devolvido por {@code GET /api/chain} do blockchain-node. */
public record Block(
        long index,
        Instant timestamp,
        BlockData data,
        String previousHash,
        String hash
) {
}
