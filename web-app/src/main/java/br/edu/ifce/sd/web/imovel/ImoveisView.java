package br.edu.ifce.sd.web.imovel;

import java.util.List;

/** Resposta de {@code GET /api/imoveis} (RF02). */
public record ImoveisView(List<Imovel> imoveis) {
}
