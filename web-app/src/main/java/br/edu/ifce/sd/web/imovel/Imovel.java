package br.edu.ifce.sd.web.imovel;

import java.time.Instant;

/**
 * Estado atual de um imóvel, projetado a partir da cadeia.
 *
 * @param cadastradoEm  data/hora do bloco {@code CADASTRO}.
 * @param atualizadoEm  data/hora do último bloco do imóvel.
 * @param ultimoBloco   índice do último bloco do imóvel.
 */
public record Imovel(
        String id,
        String endereco,
        String proprietario,
        Instant cadastradoEm,
        Instant atualizadoEm,
        long ultimoBloco
) {
}
