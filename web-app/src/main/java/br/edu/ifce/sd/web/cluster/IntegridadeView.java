package br.edu.ifce.sd.web.cluster;

import java.util.List;

/**
 * Resposta de {@code GET /api/blockchain/integridade} (RF06).
 *
 * @param valida verdadeiro somente se todos os nós disponíveis têm cadeia válida.
 */
public record IntegridadeView(boolean valida, int nosVerificados, List<IntegridadeNo> nos) {
}
