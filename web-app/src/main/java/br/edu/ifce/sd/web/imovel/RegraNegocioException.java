package br.edu.ifce.sd.web.imovel;

/** Violação de regra de negócio (ID duplicado, transferência para o mesmo proprietário). */
public class RegraNegocioException extends RuntimeException {

    public RegraNegocioException(String message) {
        super(message);
    }
}
