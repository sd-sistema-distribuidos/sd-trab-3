package br.edu.ifce.sd.blockchain.service;

/** Bloco recebido inválido ou incompatível com a cadeia. Mapeada para 422. */
public class InvalidBlockException extends RuntimeException {

    public InvalidBlockException(String message) {
        super(message);
    }
}
