package br.edu.ifce.sd.blockchain.service;

import br.edu.ifce.sd.blockchain.config.NodeRole;
import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * @param height índice do último bloco (0 = só o gênese); {@code null} se a cadeia não pôde ser lida.
 */
@JsonInclude(JsonInclude.Include.ALWAYS)
public record NodeStatus(String nodeId, NodeRole role, Long height, String lastHash, boolean valid) {
}
