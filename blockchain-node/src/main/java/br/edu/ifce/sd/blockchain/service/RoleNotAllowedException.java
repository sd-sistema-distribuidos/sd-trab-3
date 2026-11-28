package br.edu.ifce.sd.blockchain.service;

/** Operação não permitida para o papel deste nó (ex.: escrita em réplica). Mapeada para 409. */
public class RoleNotAllowedException extends RuntimeException {

    public RoleNotAllowedException(String message) {
        super(message);
    }
}
