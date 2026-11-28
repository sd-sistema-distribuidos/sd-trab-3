package br.edu.ifce.sd.web.cluster;

/**
 * Situação de um nó da blockchain (RF08). Campos do nó ficam nulos quando indisponível.
 *
 * @param coordenador se é o nó configurado como coordenador ({@code COORDINATOR_URL}).
 */
public record NoStatus(
        String no,
        String url,
        boolean disponivel,
        boolean coordenador,
        String papel,
        Long altura,
        String ultimoHash,
        Boolean valida
) {
}
