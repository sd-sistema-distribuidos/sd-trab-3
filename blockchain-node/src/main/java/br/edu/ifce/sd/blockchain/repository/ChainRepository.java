package br.edu.ifce.sd.blockchain.repository;

import br.edu.ifce.sd.blockchain.config.NodeProperties;
import br.edu.ifce.sd.blockchain.model.Block;
import br.edu.ifce.sd.blockchain.model.GenesisBlock;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

/**
 * Persiste a cadeia confirmada em {@code ${DATA_DIR}/chain.json}.
 *
 * <p>Não há cache em memória: toda leitura vai ao disco, de modo que uma
 * alteração manual do arquivo (cenário T08) é percebida pela validação.
 * A gravação é atômica: o conteúdo é escrito em um arquivo temporário no
 * mesmo diretório e depois movido sobre {@code chain.json}.
 */
@Repository
public class ChainRepository {

    static final String FILE_NAME = "chain.json";
    private static final Logger log = LoggerFactory.getLogger(ChainRepository.class);
    private static final TypeReference<List<Block>> CHAIN_TYPE = new TypeReference<>() {
    };

    private final Path dataDir;
    private final Path chainFile;
    private final ObjectMapper objectMapper;

    public ChainRepository(NodeProperties properties, ObjectMapper objectMapper) {
        this.dataDir = Path.of(properties.dataDir()).toAbsolutePath().normalize();
        this.chainFile = dataDir.resolve(FILE_NAME);
        this.objectMapper = objectMapper;
    }

    /** Cria {@code chain.json} contendo apenas o bloco gênese, caso ainda não exista. */
    @PostConstruct
    public synchronized void initialize() {
        try {
            Files.createDirectories(dataDir);
        } catch (IOException e) {
            throw new ChainStorageException("Não foi possível criar o diretório " + dataDir, e);
        }
        if (Files.notExists(chainFile)) {
            save(List.of(GenesisBlock.get()));
            log.info("Cadeia inicializada com o bloco gênese em {}", chainFile);
        } else {
            log.info("Cadeia existente encontrada em {}", chainFile);
        }
    }

    /** Lê a cadeia completa diretamente do disco. */
    public synchronized List<Block> findAll() {
        try {
            List<Block> chain = objectMapper.readValue(chainFile.toFile(), CHAIN_TYPE);
            return chain == null ? List.of() : List.copyOf(chain);
        } catch (IOException e) {
            throw new ChainStorageException("Falha ao ler " + chainFile, e);
        }
    }

    /** Último bloco da cadeia em disco. */
    public synchronized Block findLast() {
        List<Block> chain = findAll();
        if (chain.isEmpty()) {
            throw new IllegalStateException("Cadeia vazia em " + chainFile);
        }
        return chain.getLast();
    }

    /** Acrescenta um bloco ao final da cadeia (sem validar: isso cabe ao chamador). */
    public synchronized void append(Block block) {
        List<Block> chain = new ArrayList<>(findAll());
        chain.add(block);
        save(chain);
    }

    /** Substitui a cadeia inteira de forma atômica (usado também na sincronização). */
    public synchronized void save(List<Block> chain) {
        Path tmp = null;
        try {
            tmp = Files.createTempFile(dataDir, FILE_NAME + ".", ".tmp");
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(tmp.toFile(), chain);
            moveAtomically(tmp, chainFile);
        } catch (IOException e) {
            throw new ChainStorageException("Falha ao gravar " + chainFile, e);
        } finally {
            deleteQuietly(tmp);
        }
    }

    public Path getChainFile() {
        return chainFile;
    }

    private static void moveAtomically(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            log.warn("Sistema de arquivos não suporta move atômico; usando move simples");
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void deleteQuietly(Path path) {
        if (path == null) {
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            log.warn("Não foi possível remover arquivo temporário {}", path, e);
        }
    }
}
