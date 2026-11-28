package br.edu.ifce.sd.blockchain.service;

import br.edu.ifce.sd.blockchain.config.NodeProperties;
import br.edu.ifce.sd.blockchain.model.Block;
import br.edu.ifce.sd.blockchain.repository.ChainRepository;
import br.edu.ifce.sd.blockchain.repository.ChainStorageException;
import java.util.List;
import org.springframework.stereotype.Service;

/** Operações de leitura da cadeia confirmada do nó (sempre a partir do disco). */
@Service
public class ChainService {

    private final ChainRepository repository;
    private final ChainValidator validator;
    private final NodeProperties nodeProperties;

    public ChainService(ChainRepository repository, ChainValidator validator, NodeProperties nodeProperties) {
        this.repository = repository;
        this.validator = validator;
        this.nodeProperties = nodeProperties;
    }

    public List<Block> getChain() {
        return repository.findAll();
    }

    /** Valida o conteúdo atual do disco; arquivo ilegível conta como cadeia inválida. */
    public ValidationResult validate() {
        try {
            return validator.validate(repository.findAll());
        } catch (ChainStorageException e) {
            return unreadable(e);
        }
    }

    /** Status do nó calculado sobre uma única leitura do disco. */
    public NodeStatus getStatus() {
        try {
            List<Block> chain = repository.findAll();
            boolean valid = validator.validate(chain).valid();
            Block last = chain.isEmpty() ? null : chain.getLast();
            return new NodeStatus(nodeProperties.id(), nodeProperties.role(),
                    last == null ? null : last.index(),
                    last == null ? null : last.hash(),
                    valid);
        } catch (ChainStorageException e) {
            return new NodeStatus(nodeProperties.id(), nodeProperties.role(), null, null, false);
        }
    }

    private static ValidationResult unreadable(ChainStorageException e) {
        Throwable root = e;
        while (root.getCause() != null) {
            root = root.getCause();
        }
        return ValidationResult.invalid(null, "Não foi possível ler a cadeia: " + root.getMessage());
    }
}
