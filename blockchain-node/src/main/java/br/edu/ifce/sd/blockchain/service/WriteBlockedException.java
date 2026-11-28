package br.edu.ifce.sd.blockchain.service;

/** Escrita bloqueada: o bloco não obteve confirmação por maioria. Mapeada para 503. */
public class WriteBlockedException extends RuntimeException {

    public WriteBlockedException(String message) {
        super(message);
    }
}
