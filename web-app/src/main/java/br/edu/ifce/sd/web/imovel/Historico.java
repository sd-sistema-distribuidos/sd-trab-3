package br.edu.ifce.sd.web.imovel;

import java.util.List;

/** Resposta de {@code GET /api/imoveis/{id}/historico}. */
public record Historico(String imovelId, String proprietarioAtual, List<HistoricoItem> registros) {
}
