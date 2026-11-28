package br.edu.ifce.sd.web.imovel;

import br.edu.ifce.sd.web.blockchain.Operacao;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;

/** Um registro do histórico de propriedade (um bloco do imóvel). */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record HistoricoItem(
        long bloco,
        Instant timestamp,
        Operacao operacao,
        String proprietario,
        String proprietarioAnterior,
        String endereco,
        String hash
) {
}
