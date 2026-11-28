package br.edu.ifce.sd.blockchain.service;

import br.edu.ifce.sd.blockchain.model.Block;
import br.edu.ifce.sd.blockchain.model.BlockData;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * Calcula o hash SHA-256 de um bloco sobre uma representação determinística:
 * JSON canônico com chaves ordenadas alfabeticamente (em todos os níveis),
 * sem espaços, sem campos nulos, timestamps em ISO-8601 (UTC) e sem o campo {@code hash}.
 *
 * <p>Usa um {@link JsonMapper} próprio, independente da configuração do Spring,
 * para que o hash não mude caso a serialização da API seja alterada.
 */
@Service
public class HashService {

    private static final String HASH_FIELD = "hash";
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final JsonMapper canonicalMapper = JsonMapper.builder()
            .addModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
            .serializationInclusion(JsonInclude.Include.NON_NULL)
            .build();

    /** Hash do bloco, ignorando o valor atual do campo {@code hash}. */
    public String calculateHash(Block block) {
        return sha256Hex(canonicalJson(block));
    }

    /** Cria um bloco já com o hash calculado. */
    public Block seal(long index, Instant timestamp, BlockData data, String previousHash) {
        Block unsealed = new Block(index, timestamp, data, previousHash, null);
        return unsealed.withHash(calculateHash(unsealed));
    }

    /** {@code true} se o hash armazenado no bloco confere com o seu conteúdo. */
    public boolean hasValidHash(Block block) {
        return block.hash() != null && block.hash().equals(calculateHash(block));
    }

    /** Representação canônica usada como entrada do SHA-256. */
    public String canonicalJson(Block block) {
        Map<String, Object> fields = canonicalMapper.convertValue(block, MAP_TYPE);
        fields.remove(HASH_FIELD);
        try {
            return canonicalMapper.writeValueAsString(fields);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Falha ao serializar bloco para hash", e);
        }
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível", e);
        }
    }
}
