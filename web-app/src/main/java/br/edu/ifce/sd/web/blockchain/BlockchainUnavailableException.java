package br.edu.ifce.sd.web.blockchain;

/** Nenhum nó da blockchain respondeu à leitura (consulta bloqueada). */
public class BlockchainUnavailableException extends RuntimeException {

    public BlockchainUnavailableException(String message) {
        super(message);
    }
}
