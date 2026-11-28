package br.edu.ifce.sd.web.blockchain;

import com.fasterxml.jackson.annotation.JsonInclude;

/** Dados de negócio de um bloco (espelho do contrato JSON do blockchain-node). */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record BlockData(
        Operacao operacao,
        String imovelId,
        String endereco,
        String proprietario,
        String proprietarioAnterior
) {
}
