package br.edu.ifce.sd.web.blockchain;

/**
 * Resposta de {@code GET /api/status} de um nó.
 *
 * @param role   {@code COORDINATOR} ou {@code REPLICA}.
 * @param height índice do último bloco; {@code null} se o nó não conseguiu ler a cadeia.
 */
public record NodeStatus(String nodeId, String role, Long height, String lastHash, boolean valid) {
}
