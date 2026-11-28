package br.edu.ifce.sd.blockchain.model;

import java.time.Instant;

/**
 * Bloco da cadeia. O {@code hash} é o SHA-256 da representação canônica
 * dos demais campos (ver {@link br.edu.ifce.sd.blockchain.service.HashService}).
 */
public record Block(
        long index,
        Instant timestamp,
        BlockData data,
        String previousHash,
        String hash
) {

    public Block withHash(String newHash) {
        return new Block(index, timestamp, data, previousHash, newHash);
    }
}
