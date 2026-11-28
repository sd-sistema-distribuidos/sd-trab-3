package br.edu.ifce.sd.blockchain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Dados de negócio registrados em um bloco.
 *
 * <p>As anotações de validação cobrem apenas a estrutura mínima exigida pelo nó;
 * as regras de negócio (ID único, novo proprietário diferente etc.) ficam na aplicação web.
 *
 * @param proprietarioAnterior presente apenas em {@link Operacao#TRANSFERENCIA}.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record BlockData(
        @NotNull Operacao operacao,
        @NotBlank String imovelId,
        @NotBlank String endereco,
        @NotBlank String proprietario,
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
