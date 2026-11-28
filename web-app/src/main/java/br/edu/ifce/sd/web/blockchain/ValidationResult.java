package br.edu.ifce.sd.web.blockchain;

/** Resposta de {@code GET /api/chain/validate} de um nó. */
public record ValidationResult(boolean valid, Long invalidBlockIndex, String reason) {
}
