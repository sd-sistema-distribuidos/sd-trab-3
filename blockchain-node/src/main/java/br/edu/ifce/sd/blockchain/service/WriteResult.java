package br.edu.ifce.sd.blockchain.service;

import br.edu.ifce.sd.blockchain.model.Block;
import java.util.List;

/**
 * Resultado de uma escrita confirmada.
 *
 * @param confirmations total de nós que armazenaram o bloco (coordenador + réplicas).
 * @param confirmedBy   identificadores das réplicas que confirmaram.
 */
public record WriteResult(Block block, int confirmations, List<String> confirmedBy) {
}
