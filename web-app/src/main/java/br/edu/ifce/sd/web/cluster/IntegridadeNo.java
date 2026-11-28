package br.edu.ifce.sd.web.cluster;

/**
 * Resultado da validação em um nó. {@code valida}, {@code blocoInvalido} e {@code motivo}
 * ficam nulos quando o nó está indisponível.
 */
public record IntegridadeNo(
        String no,
        String url,
        boolean disponivel,
        Boolean valida,
        Long blocoInvalido,
        String motivo
) {
}
