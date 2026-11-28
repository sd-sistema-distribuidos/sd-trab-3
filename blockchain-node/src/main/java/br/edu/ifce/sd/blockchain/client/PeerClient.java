package br.edu.ifce.sd.blockchain.client;

import br.edu.ifce.sd.blockchain.model.Block;
import java.util.List;
import java.util.Optional;

/** Comunicação REST entre nós da blockchain (RD03). */
public interface PeerClient {

    /**
     * Envia um bloco candidato à réplica.
     *
     * @return a confirmação, ou vazio se a réplica rejeitou o bloco ou não respondeu a tempo.
     */
    Optional<ReplicationAck> replicate(String peerUrl, Block block);

    /** Obtém a cadeia confirmada completa de um nó. */
    List<Block> fetchChain(String nodeUrl) throws PeerUnavailableException;
}
