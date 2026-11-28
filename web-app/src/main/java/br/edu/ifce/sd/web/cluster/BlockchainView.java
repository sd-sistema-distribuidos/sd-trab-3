package br.edu.ifce.sd.web.cluster;

import br.edu.ifce.sd.web.blockchain.Block;
import java.util.List;

/**
 * Resposta de {@code GET /api/blockchain} (RF05).
 *
 * @param no     URL do nó que forneceu a cadeia (coordenador ou réplica em failover).
 * @param altura índice do último bloco.
 */
public record BlockchainView(String no, long altura, List<Block> blocos) {
}
