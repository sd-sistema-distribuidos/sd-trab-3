package br.edu.ifce.sd.blockchain.service;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Resultado da validação da cadeia.
 *
 * @param invalidBlockIndex posição (na lista) do primeiro bloco inválido; {@code null} se válida
 *                          ou se a cadeia não pôde nem ser lida.
 * @param reason            motivo da invalidez; {@code null} se válida.
 */
@JsonInclude(JsonInclude.Include.ALWAYS)
public record ValidationResult(boolean valid, Long invalidBlockIndex, String reason) {

    public static ValidationResult ok() {
        return new ValidationResult(true, null, null);
    }

    public static ValidationResult invalid(Long invalidBlockIndex, String reason) {
        return new ValidationResult(false, invalidBlockIndex, reason);
    }
}
