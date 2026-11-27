package br.edu.ifce.sd.blockchain.service;

import static org.assertj.core.api.Assertions.assertThat;

import br.edu.ifce.sd.blockchain.model.Block;
import br.edu.ifce.sd.blockchain.model.BlockData;
import br.edu.ifce.sd.blockchain.model.Operacao;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class HashServiceTest {

    private static final Instant TS = Instant.parse("2026-03-10T12:34:56.789Z");
    private static final String PREV = "a".repeat(64);

    private final HashService hashService = new HashService();

    private Block sampleBlock() {
        return hashService.seal(1, TS, BlockData.cadastro("IMV-001", "Rua A, 100", "Maria"), PREV);
    }

    @Test
    void mesmaEntradaGeraMesmoHash() {
        Block a = sampleBlock();
        Block b = sampleBlock();

        assertThat(a.hash()).isEqualTo(b.hash());
        assertThat(new HashService().calculateHash(a)).isEqualTo(a.hash());
    }

    @Test
    void hashEhSha256Hexadecimal() {
        assertThat(sampleBlock().hash()).matches("[0-9a-f]{64}");
    }

    @Test
    void campoHashNaoInfluenciaOCalculo() {
        Block block = sampleBlock();

        assertThat(hashService.calculateHash(block.withHash(null))).isEqualTo(block.hash());
        assertThat(hashService.calculateHash(block.withHash("qualquer"))).isEqualTo(block.hash());
        assertThat(hashService.canonicalJson(block)).doesNotContain("\"hash\"");
    }

    @Test
    void alterarQualquerCampoAlteraOHash() {
        Block base = sampleBlock();
        BlockData d = base.data();
        String h = base.hash();

        assertThat(hash(new Block(2, TS, d, PREV, null))).isNotEqualTo(h);
        assertThat(hash(new Block(1, TS.plusMillis(1), d, PREV, null))).isNotEqualTo(h);
        assertThat(hash(new Block(1, TS, d, "b".repeat(64), null))).isNotEqualTo(h);
        assertThat(hash(new Block(1, TS, new BlockData(Operacao.TRANSFERENCIA, d.imovelId(), d.endereco(), d.proprietario(), null), PREV, null))).isNotEqualTo(h);
        assertThat(hash(new Block(1, TS, new BlockData(d.operacao(), "IMV-002", d.endereco(), d.proprietario(), null), PREV, null))).isNotEqualTo(h);
        assertThat(hash(new Block(1, TS, new BlockData(d.operacao(), d.imovelId(), "Rua B, 100", d.proprietario(), null), PREV, null))).isNotEqualTo(h);
        assertThat(hash(new Block(1, TS, new BlockData(d.operacao(), d.imovelId(), d.endereco(), "João", null), PREV, null))).isNotEqualTo(h);
        assertThat(hash(new Block(1, TS, new BlockData(d.operacao(), d.imovelId(), d.endereco(), d.proprietario(), "José"), PREV, null))).isNotEqualTo(h);
    }

    @Test
    void jsonCanonicoTemChavesOrdenadasESemNulos() {
        String json = hashService.canonicalJson(sampleBlock());

        assertThat(json).isEqualTo(
                "{\"data\":{\"endereco\":\"Rua A, 100\",\"imovelId\":\"IMV-001\",\"operacao\":\"CADASTRO\",\"proprietario\":\"Maria\"},"
                        + "\"index\":1,\"previousHash\":\"" + PREV + "\",\"timestamp\":\"2026-03-10T12:34:56.789Z\"}");
    }

    @Test
    void hashSobreviveAIdaEVoltaEmJson() throws Exception {
        ObjectMapper apiMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        Block original = hashService.seal(2, TS,
                BlockData.transferencia("IMV-001", "Rua A, 100", "João", "Maria"), PREV);

        Block lido = apiMapper.readValue(apiMapper.writeValueAsString(original), Block.class);

        assertThat(lido).isEqualTo(original);
        assertThat(hashService.hasValidHash(lido)).isTrue();
    }

    @Test
    void hasValidHashDetectaAdulteracao() {
        Block block = sampleBlock();
        Block adulterado = new Block(block.index(), block.timestamp(),
                BlockData.cadastro("IMV-001", "Rua A, 100", "Fraudador"), block.previousHash(), block.hash());

        assertThat(hashService.hasValidHash(block)).isTrue();
        assertThat(hashService.hasValidHash(adulterado)).isFalse();
        assertThat(hashService.hasValidHash(block.withHash(null))).isFalse();
    }

    private String hash(Block block) {
        return hashService.calculateHash(block);
    }
}
