package br.edu.ifce.sd.web.imovel;

import jakarta.validation.constraints.NotBlank;

/** Corpo de {@code POST /api/imoveis/{id}/transferencias} (RF03). */
public record TransferenciaRequest(
        @NotBlank(message = "novoProprietario é obrigatório") String novoProprietario
) {
}
