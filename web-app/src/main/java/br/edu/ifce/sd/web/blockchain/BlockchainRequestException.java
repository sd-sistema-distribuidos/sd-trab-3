package br.edu.ifce.sd.web.blockchain;

/** O nó rejeitou a requisição (4xx), por exemplo dados inválidos. */
public class BlockchainRequestException extends RuntimeException {

    private final int status;

    public BlockchainRequestException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int getStatus() {
        return status;
    }
}
