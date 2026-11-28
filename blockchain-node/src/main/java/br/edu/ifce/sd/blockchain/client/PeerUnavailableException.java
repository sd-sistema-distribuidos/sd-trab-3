package br.edu.ifce.sd.blockchain.client;

/** O nó remoto não respondeu (timeout, conexão recusada) ou respondeu com erro. */
public class PeerUnavailableException extends RuntimeException {

    public PeerUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
