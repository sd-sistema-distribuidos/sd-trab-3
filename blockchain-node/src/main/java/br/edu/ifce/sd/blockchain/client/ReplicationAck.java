package br.edu.ifce.sd.blockchain.client;

/**
 * Resposta da réplica a {@code POST /api/replicate}.
 *
 * @param status {@code APPENDED} (bloco gravado agora) ou {@code ALREADY_PRESENT} (já existia).
 */
public record ReplicationAck(String nodeId, long index, String status) {

    public static final String APPENDED = "APPENDED";
    public static final String ALREADY_PRESENT = "ALREADY_PRESENT";
}
