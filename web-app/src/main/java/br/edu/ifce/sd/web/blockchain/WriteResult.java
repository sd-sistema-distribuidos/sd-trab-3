package br.edu.ifce.sd.web.blockchain;

import java.util.List;

/** Resposta de {@code POST /api/blocks} do coordenador. */
public record WriteResult(Block block, int confirmations, List<String> confirmedBy) {
}
