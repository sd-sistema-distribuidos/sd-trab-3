package br.edu.ifce.sd.web.blockchain;

/**
 * Escrita bloqueada: o coordenador está indisponível ou respondeu 503
 * (bloco sem confirmação por maioria).
 */
public class WriteBlockedException extends RuntimeException {

    public WriteBlockedException(String message) {
        super(message);
    }
}
