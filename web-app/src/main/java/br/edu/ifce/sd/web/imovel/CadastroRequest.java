package br.edu.ifce.sd.web.imovel;

import jakarta.validation.constraints.NotBlank;

/** Corpo de {@code POST /api/imoveis} (RF01). */
public record CadastroRequest(
        @NotBlank(message = "id é obrigatório") String id,
        @NotBlank(message = "endereco é obrigatório") String endereco,
        @NotBlank(message = "proprietario é obrigatório") String proprietario
) {
}
