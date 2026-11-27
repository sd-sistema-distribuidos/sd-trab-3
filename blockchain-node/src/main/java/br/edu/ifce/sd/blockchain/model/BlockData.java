package br.edu.ifce.sd.blockchain.model;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Dados de negócio registrados em um bloco.
 *
 * @param proprietarioAnterior presente apenas em {@link Operacao#TRANSFERENCIA}.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record BlockData(
        Operacao operacao,
        String imovelId,
        String endereco,
        String proprietario,
        String proprietarioAnterior
) {

    public static BlockData cadastro(String imovelId, String endereco, String proprietario) {
        return new BlockData(Operacao.CADASTRO, imovelId, endereco, proprietario, null);
    }

    public static BlockData transferencia(String imovelId, String endereco,
                                          String novoProprietario, String proprietarioAnterior) {
        return new BlockData(Operacao.TRANSFERENCIA, imovelId, endereco, novoProprietario, proprietarioAnterior);
    }
}
