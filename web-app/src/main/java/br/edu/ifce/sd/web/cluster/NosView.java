package br.edu.ifce.sd.web.cluster;

import java.util.List;

/** Resposta de {@code GET /api/nos} (RF08). */
public record NosView(int total, int disponiveis, List<NoStatus> nos) {
}
