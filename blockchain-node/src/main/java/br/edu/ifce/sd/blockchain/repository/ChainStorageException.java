package br.edu.ifce.sd.blockchain.repository;

/** Falha ao ler ou gravar a cadeia em disco (I/O ou JSON malformado). */
public class ChainStorageException extends RuntimeException {

    public ChainStorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
