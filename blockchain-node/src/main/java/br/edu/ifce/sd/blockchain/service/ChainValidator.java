package br.edu.ifce.sd.blockchain.service;

import br.edu.ifce.sd.blockchain.model.Block;
import br.edu.ifce.sd.blockchain.model.GenesisBlock;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Component;

/**
 * Valida a cadeia conforme a seção 5.5 do enunciado. Para cada bloco, na ordem:
 * <ol>
 *   <li>o bloco 0 é idêntico ao gênese esperado;</li>
 *   <li>{@code index} é sequencial (igual à posição na lista);</li>
 *   <li>{@code previousHash} é igual ao {@code hash} do bloco anterior;</li>
 *   <li>{@code hash} confere com o conteúdo do bloco.</li>
 * </ol>
 * Para no primeiro bloco inválido encontrado.
 */
@Component
public class ChainValidator {

    private final HashService hashService;

    public ChainValidator(HashService hashService) {
        this.hashService = hashService;
    }

    public ValidationResult validate(List<Block> chain) {
        if (chain == null || chain.isEmpty()) {
            return ValidationResult.invalid(null, "Cadeia vazia");
        }
        for (int i = 0; i < chain.size(); i++) {
            Block block = chain.get(i);
            long position = i;
            if (block == null) {
                return ValidationResult.invalid(position, "Bloco nulo");
            }
            if (i == 0) {
                if (!GenesisBlock.isGenesis(block)) {
                    return ValidationResult.invalid(position, "Bloco gênese difere do esperado");
                }
                continue;
            }
            if (block.index() != position) {
                return ValidationResult.invalid(position,
                        "Índice fora de sequência: esperado " + position + ", encontrado " + block.index());
            }
            Block previous = chain.get(i - 1);
            if (!Objects.equals(block.previousHash(), previous.hash())) {
                return ValidationResult.invalid(position,
                        "previousHash não corresponde ao hash do bloco " + (i - 1));
            }
            if (!hashService.hasValidHash(block)) {
                return ValidationResult.invalid(position, "Hash não corresponde ao conteúdo do bloco");
            }
        }
        return ValidationResult.ok();
    }
}
